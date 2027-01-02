package com.videotourzala.zellogateway;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.text.format.Formatter;

import java.io.BufferedInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.SocketException;
import java.net.Socket;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Local-only Orfeusz Remote endpoint.
 * The server binds to all interfaces but is intended for a trusted local Wi-Fi/LAN only.
 * No pairing or browser token is used. Any device on the reachable local network can connect.
 * No cloud service is used.
 */
public final class RemoteAccessServer {
    public interface Bridge {
        String statusJson();
        String language();
        String logsText();
        String logsText14Days();
        String settingsJson();
        String updateSetting(String key, String value);
        byte[] customRogerWav();
        String uploadCustomRogerWav(byte[] wav, String fileName);
        String deleteCustomRogerWav();
        String execute(String command);
        void logEvent(String category, String message);
    }

    public static final int PORT = 18765;
    private static final int MAX_CUSTOM_WAV_BYTES = 1024 * 1024;
    private static final int MAX_REQUEST_BODY_BYTES = 16384;
    private final Context context;
    private volatile Bridge bridge;
    private final ExecutorService clients = Executors.newCachedThreadPool();
    private volatile boolean running;
    private volatile ServerSocket serverSocket;
    private int failedAuthCount;
    private long failedAuthWindowStart;

    public RemoteAccessServer(Context context, Bridge bridge) {
        this.context = context.getApplicationContext();
        this.bridge = bridge;
    }

    public synchronized boolean start() {
        if (running) return true;
        try {
            ServerSocket newSocket = new ServerSocket();
            newSocket.setReuseAddress(true);
            newSocket.bind(new java.net.InetSocketAddress(PORT), 8);
            serverSocket = newSocket;
            running = true;
            logEvent("REMOTE", "A helyi Remote HTTP szerver elindult a " + PORT + " porton.");
            Thread acceptor = new Thread(() -> {
                while (running) {
                    try {
                        Socket socket = serverSocket.accept();
                        socket.setSoTimeout(8000);
                        clients.execute(() -> handle(socket));
                    } catch (Exception e) {
                        if (running) logEvent("REMOTE-HIBA", "HTTP fogadási hiba: " + e.getClass().getSimpleName() + ": " + safeMessage(e));
                    }
                }
            }, "OG-Remote-LAN");
            acceptor.setDaemon(true);
            acceptor.start();
            return true;
        } catch (Exception e) {
            running = false;
            logEvent("REMOTE-HIBA", "A Remote HTTP szerver nem tudott elindulni: " + e.getClass().getSimpleName() + ": " + safeMessage(e));
            closeSocket();
            return false;
        }
    }

    public synchronized void stop() {
        running = false;
        closeSocket();
        logEvent("REMOTE", "A helyi Remote HTTP szerver leállt.");
    }

    private void closeSocket() {
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) { }
        serverSocket = null;
    }

    public void setBridge(Bridge bridge) { this.bridge = bridge; }

    public boolean isRunning() { return running; }
    public String getAddress() { return findLocalIpv4(context); }
    public String getUrl() { return "http://" + getAddress() + ":" + PORT; }

    private void handle(Socket socket) {
        try (Socket s = socket;
             InputStream in = new BufferedInputStream(s.getInputStream());
             OutputStream out = s.getOutputStream()) {
            String request = readHttpLine(in);
            if (request == null) return;
            String[] first = request.split(" ");
            if (first.length < 2) { respond(out, 400, "text/plain", "Bad request"); return; }
            String method = first[0];
            String requestPath = first[1];
            String path = requestPath.split("\\?", 2)[0];
            int contentLength = 0;
            String uploadedFileName = "";
            String line;
            while ((line = readHttpLine(in)) != null && !line.isEmpty()) {
                int colon = line.indexOf(':');
                if (colon > 0) {
                    String headerName = line.substring(0, colon).trim();
                    String headerValue = line.substring(colon + 1).trim();
                    if ("content-length".equalsIgnoreCase(headerName)) {
                        try { contentLength = Integer.parseInt(headerValue); }
                        catch (Exception e) { respond(out, 400, "text/plain; charset=utf-8", "Érvénytelen Content-Length."); return; }
                    } else if ("x-file-name".equalsIgnoreCase(headerName)) {
                        uploadedFileName = headerValue;
                    }
                }
            }
            int bodyLimit = "/api/roger/custom-wav".equals(path) ? MAX_CUSTOM_WAV_BYTES : MAX_REQUEST_BODY_BYTES;
            if (contentLength < 0) { respond(out, 400, "text/plain; charset=utf-8", "Érvénytelen kérésméret."); return; }
            if (contentLength > bodyLimit) { respond(out, 413, "text/plain; charset=utf-8", "A feltöltött fájl legfeljebb 1 MB lehet."); return; }
            byte[] requestBody = new byte[contentLength];
            int bodyRead = 0;
            while (bodyRead < contentLength) {
                int n = in.read(requestBody, bodyRead, contentLength - bodyRead);
                if (n < 0) { respond(out, 400, "text/plain; charset=utf-8", "A kérés törzse hiányos."); return; }
                bodyRead += n;
            }
            String body = new String(requestBody, StandardCharsets.UTF_8);

            if ("/".equals(path)) {
                Bridge current = bridge;
                respond(out, 200, "text/html; charset=utf-8", dashboardHtml(current == null ? "hu" : current.language()));
                return;
            }
            if ("/banner.png".equals(path)) {
                respondBytes(out, 200, "image/png", readBanner());
                return;
            }
            if (path.startsWith("/roger/") && path.endsWith(".wav")) {
                String tone = path.substring("/roger/".length(), path.length() - 4);
                if ("5".equals(tone) || "custom".equals(tone)) {
                    Bridge current = bridge;
                    byte[] custom = current == null ? null : current.customRogerWav();
                    if (custom == null || custom.length < 44) {
                        respond(out, 404, "text/plain; charset=utf-8", "Nincs feltöltött saját Roger WAV.");
                        return;
                    }
                    respondBytes(out, 200, "audio/wav", custom);
                    return;
                }
                if (!tone.matches("[0-4]")) {
                    respond(out, 404, "text/plain; charset=utf-8", "Roger hang nem található");
                    return;
                }
                respondBytes(out, 200, "audio/wav", readRogerTone(Integer.parseInt(tone)));
                return;
            }
            if ("/health".equals(path)) {
                respond(out, 200, "application/json", "{\"service\":\"OG Remote LAN\",\"running\":" + running + "}");
                return;
            }
            // Custom Roger WAV upload is limited to a validated 1 MB WAV file.
            if ("/api/roger/custom-wav".equals(path) && "POST".equalsIgnoreCase(method)) {
                Bridge current = bridge;
                String fileName;
                try { fileName = java.net.URLDecoder.decode(uploadedFileName, "UTF-8"); }
                catch (Exception ignored) { fileName = uploadedFileName; }
                String result = current == null ? "A Gateway kezelőfelülete átmenetileg nem érhető el."
                        : current.uploadCustomRogerWav(requestBody, fileName);
                boolean success = result != null && result.startsWith("OK:");
                respond(out, success ? 200 : 400, "application/json; charset=utf-8",
                        "{\"result\":\""+jsonEscape(result == null ? "Sikertelen WAV-feltöltés." : result)+"\"}");
            } else if ("/api/roger/custom-wav".equals(path) && "DELETE".equalsIgnoreCase(method)) {
                Bridge current = bridge;
                String result = current == null ? "A Gateway kezelőfelülete átmenetileg nem érhető el."
                        : current.deleteCustomRogerWav();
                boolean success = result != null && result.startsWith("OK:");
                respond(out, success ? 200 : 400, "application/json; charset=utf-8",
                        "{\"result\":\""+jsonEscape(result == null ? "Sikertelen törlés." : result)+"\"}");
            // No token or browser pairing: API is available to reachable LAN clients.
            } else if ("/api/settings".equals(path) && "GET".equalsIgnoreCase(method)) {
                Bridge current = bridge;
                respond(out, 200, "application/json; charset=utf-8", current == null ? "{}" : current.settingsJson());
            } else if ("/api/settings".equals(path) && "POST".equalsIgnoreCase(method)) {
                String key = valueFromBody(body, "key");
                String value = valueFromBody(body, "value");
                Bridge current = bridge;
                String result = current == null ? "A Gateway kezelőfelülete átmenetileg nem érhető el." : current.updateSetting(key, value);
                respond(out, 200, "application/json; charset=utf-8", "{\"result\":\"" + jsonEscape(result) + "\"}");
            } else if ("/api/status".equals(path)) {
                Bridge current = bridge;
                respond(out, 200, "application/json; charset=utf-8", current == null ? "{\"error\":\"Gateway UI is temporarily unavailable\"}" : current.statusJson());
            } else if ("/api/logs".equals(path)) {
                Bridge current = bridge;
                respond(out, 200, "text/plain; charset=utf-8", current == null ? "A napló átmenetileg nem érhető el." : current.logsText());
            } else if ("/api/logs/14d".equals(path)) {
                Bridge current = bridge;
                respond(out, 200, "text/plain; charset=utf-8", current == null ? "A napló átmenetileg nem érhető el." : current.logsText14Days());
            } else if ("/api/report".equals(path)) {
                Bridge current = bridge;
                String report = current == null ? "A Gateway kezelőfelülete átmenetileg nem érhető el." :
                        "ORFEUSZ GATEWAY – HIBAJELENTÉS\\n\\nÁllapot: " + current.statusJson()
                                + "\\n\\nDiagnosztikai napló:\\n" + current.logsText();
                respond(out, 200, "text/plain; charset=utf-8", report);
            } else if ("/api/command".equals(path) && "POST".equalsIgnoreCase(method)) {
                String command = valueFromBody(body, "command");
                Bridge current = bridge;
                String result = current == null ? "A Gateway kezelőfelülete átmenetileg nem érhető el." : current.execute(command);
                respond(out, 200, "application/json; charset=utf-8", "{\"result\":\"" + jsonEscape(result) + "\"}");
            } else {
                respond(out, 404, "application/json", "{\"error\":\"Not found\"}");
            }
        } catch (Exception e) {
            // Browsers may cancel a fetch or close the page while the server is
            // responding. These normal client-side disconnects are not Gateway errors.
            if (isExpectedClientDisconnect(e)) return;
            logEvent("REMOTE-HIBA", "HTTP kérés feldolgozási hiba: " + e.getClass().getSimpleName() + ": " + safeMessage(e));
        }
    }

    private static String readHttpLine(InputStream input) throws Exception {
        StringBuilder line = new StringBuilder();
        int value;
        while ((value = input.read()) != -1) {
            if (value == '\n') return line.toString();
            if (value != '\r') {
                if (line.length() >= 8192) throw new java.io.IOException("HTTP header line too long");
                line.append((char) value);
            }
        }
        return line.length() == 0 ? null : line.toString();
    }

    private static boolean isExpectedClientDisconnect(Exception error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SocketException) {
                String message = current.getMessage();
                if (message == null) return false;
                String normalized = message.toLowerCase(Locale.ROOT);
                return normalized.contains("connection reset")
                        || normalized.contains("broken pipe")
                        || normalized.contains("connection abort");
            }
            current = current.getCause();
        }
        return false;
    }

    private void logEvent(String category, String message) {
        try {
            Bridge current = bridge;
            if (current != null) current.logEvent(category, message);
        } catch (Exception ignored) { }
    }

    private static String safeMessage(Exception e) {
        String message = e.getMessage();
        return message == null ? "nincs részletes hibaüzenet" : message;
    }

    private static void respond(OutputStream out, int status, String type, String body) throws Exception {
        respondBytes(out, status, type, body.getBytes(StandardCharsets.UTF_8));
    }

    private static void respondBytes(OutputStream out, int status, String type, byte[] bytes) throws Exception {
        String label = status == 200 ? "OK" : (status == 401 ? "Unauthorized"
                : (status == 404 ? "Not Found" : (status == 413 ? "Payload Too Large"
                : (status == 429 ? "Too Many Requests" : "Bad Request"))));
        String header = "HTTP/1.1 " + status + " " + label + "\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + bytes.length + "\r\n"
                + "Connection: close\r\n"
                + "Cache-Control: no-store\r\n"
                + "X-Content-Type-Options: nosniff\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.US_ASCII));
        out.write(bytes);
        out.flush();
    }

    private byte[] readBanner() throws Exception {
        try (java.io.InputStream input = context.getAssets().open("Orfeuszbanner.png");
             java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toByteArray();
        }
    }

    private byte[] readRogerTone(int tone) throws Exception {
        String[] files = {"01_Emelkedo.wav", "02_Lepegeto.wav", "03_Felfuto.wav",
                "04_Lefuto.wav", "05_Digitalis.wav"};
        try (java.io.InputStream input = context.getAssets().open("roger/" + files[tone]);
             java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toByteArray();
        }
    }

    private String dashboardHtml(String selectedLanguage) {
        String safeLanguage = "en".equals(selectedLanguage) || "de".equals(selectedLanguage) || "ru".equals(selectedLanguage) ? selectedLanguage : "hu";
        return "<!doctype html><html lang='" + safeLanguage + "'><head><meta charset='utf-8'>"
          + "<meta name='viewport' content='width=device-width,initial-scale=1,viewport-fit=cover'>"
          + "<meta name='theme-color' content='#101010'><title>Orfeusz Gateway – Remote</title><style>"
          + ":root{color-scheme:dark;--bg:#101010;--panel:#1b1b1b;--panel2:#222;--line:#383838;--orange:#f36c21;--text:#f4f4f4;--muted:#aaa;--green:#61d995;--red:#ff7777}"
          + "*{box-sizing:border-box}body{margin:0;background:radial-gradient(ellipse at 50% -15%,#3b1b0c 0,#17110e 34%,var(--bg) 72%);color:var(--text);font:15px/1.5 system-ui,-apple-system,Segoe UI,Roboto,Arial,sans-serif;min-height:100vh}"
          + ".shell{width:min(1180px,100%);margin:0 auto;padding:clamp(12px,2.5vw,28px)}.hero{background:#080808;border:1px solid #452311;border-radius:18px;overflow:hidden;box-shadow:0 12px 40px #0009;margin-bottom:18px}.hero img{display:block;width:100%;height:auto;max-height:300px;object-fit:contain;background:#080808}.herofoot{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:12px 18px;border-top:1px solid #392013}.brand{font-weight:800;letter-spacing:.11em}.brand em{font-style:normal;color:var(--orange)}.sub{font-size:12px;color:var(--muted);letter-spacing:.12em;text-transform:uppercase}"
          + ".layout{display:grid;grid-template-columns:minmax(0,1.15fr) minmax(300px,.85fr);gap:16px;align-items:start}.stack{display:grid;gap:16px}.card{background:linear-gradient(145deg,#202020,var(--panel));border:1px solid var(--line);border-radius:16px;padding:clamp(15px,2vw,22px);box-shadow:0 8px 24px #0005;min-width:0}.card h2{font-size:17px;margin:0 0 14px;display:flex;align-items:center;gap:9px}.card h2:before{content:'';width:4px;height:18px;border-radius:4px;background:var(--orange)}.muted{color:var(--muted)}.connect{display:grid;grid-template-columns:minmax(0,1fr) auto;gap:10px}.field{width:100%;min-width:0;background:#101010;border:1px solid #555;color:white;border-radius:10px;padding:13px 14px;font:inherit;font-size:17px;letter-spacing:.12em}.btn{border:0;border-radius:10px;background:var(--orange);color:#17100b;font-family:inherit;font-size:14px;font-weight:700;line-height:1.2;padding:13px 16px;min-height:46px;cursor:pointer;transition:filter .15s,transform .15s}.btn:hover{filter:brightness(1.12)}.btn:active{transform:translateY(1px)}.btn.secondary{background:#333;color:#fff;border:1px solid #555}.btn.danger{background:#9e2924;color:#fff;border:1px solid #d34b3f}.btn.ghost{background:#282828;color:#eee;border:1px solid #444}.btnrow{display:flex;flex-wrap:wrap;gap:9px}.msg{margin-top:10px;min-height:22px;font-size:13px}.ok{color:var(--green)}.bad{color:var(--red)}.statusgrid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px}.stat-action{width:100%;text-align:left;cursor:pointer;color:inherit;font:inherit;transition:border-color .15s,transform .15s}.stat-action:hover,.stat-action:focus-visible{border-color:var(--orange);outline:none;transform:translateY(-1px)}.stat-hint{display:block;font-size:10px;color:var(--orange);margin-top:5px}.stat{background:#111;border:1px solid #383838;border-radius:12px;padding:13px;min-width:0}.stat small{display:block;color:var(--muted);font-size:12px;margin-bottom:5px}.stat strong{font-size:17px;display:block;overflow-wrap:anywhere}.stat .good{color:var(--green)}.stat .warn{color:var(--orange)}.statusnote{font-size:12px;color:var(--muted);margin:12px 0 0}.refreshbar{display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap}.refreshbar .statusnote{flex:1;min-width:180px}.refresh-toggle{font-size:12px;padding:8px 12px;min-height:36px}.refresh-toggle.active{border-color:#d97822;color:#ffbd70;background:#38230f}.stat strong{font-size:clamp(16px,2vw,20px)}.stat:first-child{border-color:#70401f}.stat:first-child strong{color:#ff9a54}.actionhint{font-size:12px;color:var(--muted);margin:10px 0 0}.tempnote{font-size:11px;color:#999;margin:8px 0 0}.logline{padding:3px 0;border-bottom:1px solid #222;white-space:pre-wrap;overflow-wrap:anywhere}.logline.error{color:#ffd36a!important;font-weight:800;background:#3a260b;border:1px solid #8a5b16;border-left:4px solid #ff9a24;border-radius:7px;padding:8px 10px;margin:0 0 7px}.logline.warn{color:#ffc86b;background:#211a0d;border-left:3px solid #c58a27;border-radius:5px;padding:6px 9px;margin:0 0 6px}.logline:not(.error):not(.warn){padding:7px 9px;margin:0 0 6px;border:1px solid #292929;border-left:3px solid #555;border-radius:5px;background:#101010}.logline.warn{color:#ffc078}.logtools{display:flex;flex-wrap:wrap;gap:8px;margin-bottom:10px}.logtabs{display:flex;gap:8px;margin:0 0 10px}.logtab{flex:1;border:1px solid #444;border-radius:9px;background:#171717;color:#bbb;padding:10px 14px;font:inherit;font-weight:700;cursor:pointer}.logtab.active{background:#f36c21;border-color:#f36c21;color:#17100b}.search{flex:1 1 180px;background:#101010;color:#fff;border:1px solid #444;border-radius:9px;padding:11px 12px;font:inherit;min-width:0}.logview{height:360px;max-height:55vh;overflow:auto;background:#0b0b0b;border:1px solid #303030;border-radius:10px;padding:12px;color:#ddd;font:12px/1.5 ui-monospace,SFMono-Regular,Consolas,monospace;margin:0;white-space:normal}.logline{display:block;white-space:pre-wrap;overflow-wrap:anywhere}.foot{text-align:center;color:#777;font-size:12px;padding:20px 8px}.pill{display:inline-flex;align-items:center;gap:7px;border:1px solid #454545;background:#171717;border-radius:999px;padding:6px 10px;color:#bbb;font-size:12px}.dot{width:7px;height:7px;border-radius:50%;background:#777}.dot.live{background:var(--green);box-shadow:0 0 10px #61d99588}"
          + ".offline-banner{display:none;margin:0 0 16px;padding:15px 18px;border:2px solid #d34b3f;border-radius:13px;background:#501b18;color:#fff;font-weight:800;font-size:17px;letter-spacing:.02em;box-shadow:0 0 22px #d34b3f44}.offline-banner:before{content:\"!\";display:inline-flex;align-items:center;justify-content:center;width:25px;height:25px;margin-right:10px;border-radius:50%;background:#fff;color:#9e2924;font-weight:900}.offline-banner small{display:block;margin:4px 0 0 36px;color:#ffd9d5;font-size:12px;font-weight:500}"
          + "@media(max-width:760px){.shell{padding:10px}.hero{border-radius:12px;margin-bottom:12px}.hero img{max-height:190px}.herofoot{padding:9px 12px;align-items:flex-start;flex-direction:column;gap:4px}.layout{grid-template-columns:1fr;gap:12px}.stack{gap:12px}.card{border-radius:13px;padding:15px}.connect{grid-template-columns:1fr}.connect .btn{width:100%}.btnrow .btn{flex:1 1 145px}.logview{height:300px;max-height:48vh}.statusgrid{grid-template-columns:1fr 1fr}.status{min-height:100px}}@media(min-width:761px){.logs-card{grid-column:1/-1}.logs-card .logview{height:420px}}"
          + "</style></head><body style='visibility:hidden'><main class='shell'><header class='hero'><img src='/banner.png' alt='Orfeusz Gateway – Android, Zello, rádió'><div class='herofoot'><div class='brand'>ORFEUSZ <em>GATEWAY</em> <span class='sub'>/ remote console</span></div><span class='pill'><i class='dot' id='liveDot'></i><span id='liveState'>Nincs kapcsolat</span></span></div></header>"
          + "<section class='card' style='margin:0 0 16px;border:1px solid #444'><h2 style='margin:0 0 8px'>A kapuállomás hálózati jelerőssége</h2><div id='networkSignal' style='font-size:20px;font-weight:800;color:#aaa'>Adatok betöltése…</div><div id='networkWarning' style='display:none;margin-top:8px;padding:10px;border-radius:9px;background:#4b1717;color:#ffd9d9;font-weight:600'>Gyenge a kapuállomás hálózati jele. Keress jobb elhelyezést, és ne zárd a kapuállomást fém dobozba.</div></section>"
          + "<section class='layout'><div class='stack'><article class='card' id='connectCard'><h2>Kapcsolódás</h2><p class='muted' style='margin:-5px 0 12px'>Olvasd be a Gateway képernyőjén látható QR-kódot, vagy másold be a helyi címet a böngészőbe.</p><div class='msg' id='msg' role='status'></div></article>"
          + "<article class='card'><h2>Gateway állapota</h2><div class='statusgrid' id='status'><div class='stat'><small>Gateway</small><strong>Várakozás</strong></div><div class='stat'><small>USB-adapter</small><strong>–</strong></div><div class='stat'><small>Akkumulátor</small><strong>–</strong></div><div class='stat'><small>Időjárás-felolvasás</small><strong>–</strong></div></div><div class='refreshbar'><p class='statusnote' id='lastUpdate'>Az állapot a csatlakozás után jelenik meg.</p><button class='btn ghost refresh-toggle' id='liveRefreshBtn' type='button' onclick='toggleLiveRefresh()'>Élő frissítés: KI</button></div><p class='tempnote'>* A hőmérséklet az Android akkumulátor-hőmérséklet érzékelőjének adata, nem a processzoré.</p><hr style='border-color:#383838;margin:14px 0'><h3 style='font-size:14px;margin:0 0 8px'>USB és rádiós kapcsolat</h3><div class='statusgrid' id='radioStatus'></div><hr style='border-color:#383838;margin:14px 0'><h3 style='font-size:14px;margin:0 0 8px'>TTS és időzítés</h3><div class='statusgrid' id='ttsStatus'></div></article></div>"
          + "<div class='stack'><article class='card'><h2>Vezérlés</h2><p class='muted' style='margin:-5px 0 14px'>Műveletek a helyi Gateway eszközön.</p><div class='btnrow'><button class='btn' onclick=\"cmd('usb_restart')\">USB-kapcsolat újraindítása</button><button class='btn' id='bleRestartBtn' style='display:none' onclick=\"cmd('ble_restart')\">BLE újraindítás</button><button class='btn danger' onclick=\"stopGateway()\">Gateway leállítása</button></div><p class='muted' style='font-size:12px;margin:13px 0 0'>A Gateway leállítása megszakítja a rádiós kapcsolatot és bezárja az alkalmazás működését.</p></article>"
          + "<div class='logtabs' style='grid-column:1/-1'><button class='logtab active' id='settingsTabGeneral' onclick=\"setSettingsTab('general')\">Általános</button><button class='logtab' id='settingsTabVox' onclick=\"setSettingsTab('vox')\">VOX</button></div>"
          + "<article class='card' id='settingsGeneral'><h2>Távoli beállítások</h2><p class='muted' style='margin:-5px 0 12px'>A módosítások közvetlenül a Gateway helyi beállításaiba mentődnek.</p><label for='remoteVolume' style='display:block;font-weight:700'>Globális Android média-hangerő (OG teljes médiahangereje)</label><p class='muted' style='font-size:12px;margin:4px 0 10px'>Ez nem külön TTS-hangerő: az Android globális STREAM_MUSIC hangerőszintjét állítja, ugyanazt, amelyet az OG Beállítások csúszkája is kezel.</p><div style='display:flex;align-items:center;gap:12px'><input id='remoteVolume' type='range' min='0' max='10' step='1' value='5' style='flex:1;accent-color:var(--orange)' oninput='updateRemoteVolumeLabel()' onchange='saveRemoteVolume()'><strong id='remoteVolumeValue'>5 / 10</strong></div><div class='msg' id='volumeMsg' role='status'></div><hr style='border-color:#383838;margin:14px 0'><label for='trillaVolume' style='display:block;font-weight:700;margin:12px 0 4px'>Roger és adásvégi hangjelzés hangereje</label><div style='display:flex;align-items:center;gap:12px'><input class='field' id='trillaVolume' type='range' min='0' max='100' step='1' value='100' style='flex:1;accent-color:var(--orange)' oninput='updateTrillaVolumeLabel()' onchange='saveTrillaVolume()'><strong id='trillaVolumeValue'>100%</strong></div><div class='msg' id='trillaVolumeMsg' role='status'></div><label><input type='checkbox' id='rgrEnabled' onchange=\"saveRemoteSetting('rogerEnabled','rgrEnabled')\"> Roger hangjelzés</label><label style='display:block;margin:10px 0 4px'>Roger hang</label><select class='field' id='rgrTone' onchange=\"saveRemoteSetting('rogerTone','rgrTone')\" style='letter-spacing:normal'><option value='0'>01 – Emelkedő</option><option value='1'>02 – Lépegető</option><option value='2'>03 – Felfutó</option><option value='3'>04 – Lefutó</option><option value='4'>05 – Digitális</option><option value='5'>06 – Saját WAV</option></select><div class='btnrow' style='margin-top:8px'><button class='btn secondary' type='button' onclick='previewRogerTone()'>▶ Roger hang meghallgatása</button></div><audio id='rogerPreview' preload='none'></audio><div class='card' style='margin-top:12px;padding:12px;background:#111'><strong>Saját Roger WAV</strong><p class='actionhint' id='customRogerInfo'>Nincs saját WAV feltöltve.</p><input class='field' id='customRogerFile' type='file' accept='.wav,audio/wav,audio/x-wav' style='letter-spacing:normal;font-size:13px' onchange='showSelectedRogerFileName()'><div class='btnrow' style='margin-top:8px'><button class='btn' type='button' onclick='uploadCustomRogerWav()'>WAV feltöltése (max. 1 MB)</button><button class='btn danger' id='customRogerDeleteBtn' type='button' onclick='deleteCustomRogerWav()'>Saját WAV törlése</button></div></div><hr style='border-color:#383838;margin:14px 0'><h3 style='font-size:15px;margin:0 0 8px'>Időzített üzemszünet</h3><label><input type='checkbox' id='gatewayScheduleEnabled' onchange=\"saveRemoteSetting('gatewayScheduleEnabled','gatewayScheduleEnabled')\"> Napi időzítés bekapcsolása</label><div class='statusgrid' style='margin-top:10px'><label>Bekapcsolt időszak kezdete<input class='field' type='time' id='gatewayScheduleStart' onchange=\"saveRemoteSetting('gatewayScheduleStart','gatewayScheduleStart')\" value='22:00' style='margin-top:5px;letter-spacing:normal'></label><label>Újraindítás időpontja<input class='field' type='time' id='gatewayScheduleEnd' onchange=\"saveRemoteSetting('gatewayScheduleEnd','gatewayScheduleEnd')\" value='06:00' style='margin-top:5px;letter-spacing:normal'></label></div><p class='actionhint'>Az időszakban a rádiós átjátszás szünetel, de a háttérszolgáltatás és a Remote kapcsolat aktív marad. Adás után a kikapcsolás 5 percenként újraellenőrződik, legalább 10 perc adásmentes időig.</p><hr style='border-color:#383838;margin:14px 0'><label><input type='checkbox' id='weatherEnabled' onchange=\"saveRemoteSetting('weatherEnabled','weatherEnabled')\"> Időjárás óránkénti felolvasása</label><hr style='border-color:#383838;margin:14px 0'><label><input type='checkbox' id='stationEnabled' onchange=\"saveRemoteSetting('stationIdEnabled','stationEnabled')\"> Óránkénti állomásazonosító</label><hr style='border-color:#383838;margin:14px 0'><h3>Adásvégi visszacsapás</h3><label><input type='checkbox' id='rfConfirmEnabled' onchange=\"saveRemoteSetting('radioToZelloConfirmEnabled','rfConfirmEnabled')\"> Rádió → Zello adásvégi jelzés</label><label style='display:block;margin:10px 0 4px'>Visszacsapás hangja</label><select class='field' id='rfConfirmTone' onchange=\"saveRemoteSetting('radioToZelloConfirmTone','rfConfirmTone')\" style='letter-spacing:normal'><option value='0'>01 – Emelkedő</option><option value='1'>02 – Lépegető</option><option value='2'>03 – Felfutó</option><option value='3'>04 – Lefutó</option><option value='4'>05 – Digitális</option><option value='5'>06 – Saját WAV</option></select><div class='btnrow' style='margin-top:8px'><button class='btn secondary' type='button' onclick='previewRadioToZelloTone()'>▶ Visszacsapás hangjának meghallgatása</button></div><label style='display:block;margin:10px 0 4px'>Állomásazonosító szövege (max. 160 karakter)</label><textarea class='field' id='stationText' onchange=\"saveRemoteSetting('stationIdText','stationText')\" rows='3' maxlength='160' style='letter-spacing:normal;font-size:14px'></textarea><div class='btnrow' style='margin-top:12px'><button class='btn ghost' onclick='loadRemoteSettings()'>Beállítások újratöltése</button></div><div class='msg' id='settingsMsg' role='status'></div><p class='actionhint'>A helyadat-engedélyt és az Android rendszerengedélyeket továbbra is helyben, a Gateway készüléken kell megadni.</p></article>"
          + "<article class='card' id='settingsVox' style='display:none'><h2>VOX beállítások</h2><p class='muted' style='margin:-5px 0 14px'>A VOX pilot és a Papagáj VOX érzékelésének távoli beállításai. Az értékek a Gateway készüléken mentődnek.</p><div class='stat'><small>VOX üzemmód</small><strong id='voxModeState'>–</strong></div><hr style='border-color:#383838;margin:14px 0'><label for='voxPilotVolume' style='display:block;font-weight:700'>VOX pilot hangereje</label><p class='muted' style='font-size:12px'>Állítsd olyan hangerőre, hogy a vételező rádió hangszórójában ne hallatszon lüktetés vagy zavaró háttérhang.</p><div style='display:flex;align-items:center;gap:12px'><input id='voxPilotVolume' type='range' min='0' max='100' step='1' value='5' style='flex:1;accent-color:var(--orange)' oninput='updateVoxPilotLabel()' onchange=\"saveVoxSetting('voxVolumePercent','voxPilotVolume','voxPilotMsg')\"><strong id='voxPilotValue'>5%</strong></div><div class='msg' id='voxPilotMsg' role='status'></div><hr style='border-color:#383838;margin:14px 0'><label for='voxSensitivity' style='display:block;font-weight:700'>VOX érzékenység</label><div style='display:flex;align-items:center;gap:12px'><input id='voxSensitivity' type='range' min='1' max='10' step='1' value='5' style='flex:1;accent-color:var(--orange)' oninput='updateVoxSensitivityLabel()' onchange=\"saveVoxSetting('voxSensitivity','voxSensitivity','voxSensitivityMsg')\"><strong id='voxSensitivityValue'>5/10</strong></div><div class='msg' id='voxSensitivityMsg' role='status'></div><hr style='border-color:#383838;margin:14px 0'><label for='voxTimeout' style='display:block;font-weight:700'>VOX timeout / csendidő</label><div style='display:flex;align-items:center;gap:12px'><input id='voxTimeout' type='range' min='200' max='2000' step='100' value='600' style='flex:1;accent-color:var(--orange)' oninput='updateVoxTimeoutLabel()' onchange=\"saveVoxSetting('voxTimeoutMs','voxTimeout','voxTimeoutMsg')\"><strong id='voxTimeoutValue'>600 ms</strong></div><div class='msg' id='voxTimeoutMsg' role='status'></div><p class='actionhint'>A VOX érzékenység és timeout a Papagáj hangmotorjára azonnal érvényesül, ha az aktív.</p></article>"
          + "<article class='card'><h2>Diagnosztika</h2><p class='muted' style='margin:-5px 0 14px'>A Gateway által megőrzött napló és hibajelentés.</p><div class='btnrow'><button class='btn ghost' onclick='downloadLogs24h()'>24 órás napló letöltése</button><button class='btn ghost' onclick='downloadLogs14d()'>14 napos napló letöltése</button><button class='btn secondary' onclick='downloadReport()'>Hibajelentés megosztása</button></div></article></div>"
          + "<article class='card logs-card'><h2>Diagnosztikai napló</h2><div class='logtabs'><button class='logtab' id='tabTts' onclick=\"setLogTab('tts')\">TTS</button><button class='logtab active' id='tabGateway' onclick=\"setLogTab('gateway')\">Gateway</button><button class='logtab' id='tabPapagaj' onclick=\"setLogTab('papagaj')\">Papagáj</button><button class='logtab' id='tabRemote' onclick=\"setLogTab('remote')\">Remote</button></div><div class='logtools'><input class='search' id='logFilter' placeholder='Keresés a naplóban…' oninput='filterLogs()'><span class='pill' id='logCount'>Nincs betöltve</span></div><div class='logview' id='logs' role='log' aria-live='polite'>A napló még nincs betöltve.</div></article></section><footer class='foot'>ORFEUSZ GATEWAY · Helyi hálózati kezelőfelület · Nincs felhőkapcsolat</footer></main>"
          + "<script>const UI_LANG='" + safeLanguage + "';const I18N={" +
           "           'Kapcsolódás':['Connect','Verbinden','Подключение']," +
           "'Vezérlés':['Controls','Steuerung','Управление']," +
           "'Általános':['General','Allgemein','Общие']," +
           "'Távoli beállítások':['Remote settings','Remote-Einstellungen','Удалённые настройки']," +
           "" +
           "'Újratöltés':['Reload','Neu laden','Перезагрузить']," +
           "'USB és rádiós kapcsolat':['USB and radio connection','USB- und Funkverbindung','USB- и радиосоединение']," +
           "'TTS és időzítés':['TTS and timing','TTS und Zeitsteuerung','TTS и таймер']," +
           "'VOX beállítások':['VOX settings','VOX-Einstellungen','Настройки VOX']," +
           "'Papagáj mód':['Voice Repeater mode','Sprachrepeater-Modus','Режим голосового ретранслятора']," +
           "           'Nincs kapcsolat':['No connection','Keine Verbindung','Нет соединения'],'NINCS KAPCSOLAT':['NO CONNECTION','KEINE VERBINDUNG','НЕТ СОЕДИНЕНИЯ'],'Orfeusz Gateway – Remote':['Orfeusz Gateway – Remote','Orfeusz Gateway – Remote','Orfeusz Gateway – Remote']," +
          "'A Gateway jelenleg nem érhető el. Ellenőrizd a helyi Wi-Fi- vagy hotspotkapcsolatot.':['Gateway is currently unreachable. Check the local Wi-Fi or hotspot connection.','Das Gateway ist derzeit nicht erreichbar. Überprüfe die lokale WLAN- oder Hotspotverbindung.','Шлюз сейчас недоступен. Проверьте локальное подключение Wi-Fi или точки доступа.']," +
          "'Első csatlakozás':['First connection','Erste Verbindung','Первое подключение']," +
          "'Gateway állapota':['Gateway status','Gateway-Status','Состояние шлюза']," +
           "'Gateway üzemidő':['Gateway uptime','Gateway-Betriebszeit','Время работы шлюза']," +
           "'USB-adapter üzemidő':['USB adapter uptime','USB-Adapter-Betriebszeit','Время работы USB-адаптера']," +
          "'Várakozás':['Waiting','Warten','Ожидание']," +
          "'USB-adapter':['USB adapter','USB-Adapter','USB-адаптер']," +
          "'Akkumulátor':['Battery','Akku','Аккумулятор']," +
          "'Időjárás-felolvasás':['Weather announcements','Wetteransage','Озвучивание погоды']," +
          "'Az állapot a csatlakozás után jelenik meg.':['Status appears after connecting.','Der Status wird nach dem Verbinden angezeigt.','Состояние появится после подключения.']," +
          "'* A hőmérséklet az Android akkumulátor-hőmérséklet érzékelőjének adata, nem a processzoré.':['* Temperature is read from the Android battery temperature sensor, not the CPU.','* Die Temperatur stammt vom Android-Akkutemperatursensor, nicht von der CPU.','* Температура считывается с датчика аккумулятора Android, а не процессора.']," +
          "'Állapot frissítése':['Refresh status','Status aktualisieren','Обновить состояние']," +
          "'Vezérlés':['Controls','Steuerung','Управление']," +
          "'Műveletek a helyi Gateway eszközön.':['Actions on the local Gateway device.','Aktionen auf dem lokalen Gateway-Gerät.','Действия на локальном устройстве шлюза.']," +
          "'USB-kapcsolat újraindítása':['Restart USB connection','USB-Verbindung neu starten','Перезапустить USB-соединение']," +
          "'Gateway leállítása':['Stop Gateway','Gateway stoppen','Остановить шлюз']," +
          "'A Gateway leállítása megszakítja a rádiós kapcsolatot és bezárja az alkalmazás működését.':['Stopping the Gateway disconnects the radio and closes the application operation.','Beim Stoppen des Gateways wird die Funkverbindung getrennt und der App-Betrieb beendet.','Остановка шлюза разрывает радиосоединение и завершает работу приложения.']," +
          "'Diagnosztika':['Diagnostics','Diagnose','Диагностика']," +
          "'A Gateway által megőrzött napló és hibajelentés.':['Gateway logs and error report.','Gateway-Protokoll und Fehlerbericht.','Журнал и отчет об ошибках шлюза.']," +
          "'Napló frissítése':['Refresh logs','Protokoll aktualisieren','Обновить журнал']," +
          "'Napló letöltése':['Download logs','Protokoll herunterladen','Скачать журнал']," +
          "'Hibajelentés megosztása':['Share error report','Fehlerbericht teilen','Поделиться отчетом об ошибке']," +
          "'Diagnosztikai napló':['Diagnostic log','Diagnoseprotokoll','Журнал диагностики']," +
          "'Papagáj':['Voice Repeater','Sprachrepeater','Голосовой ретранслятор']," +
          "'Keresés a naplóban…':['Search logs…','Protokoll durchsuchen…','Поиск в журнале…']," +
          "'Nincs betöltve':['Not loaded','Nicht geladen','Не загружено']," +
          "'A napló még nincs betöltve.':['The log has not been loaded yet.','Das Protokoll wurde noch nicht geladen.','Журнал еще не загружен.']," +
          "'Helyi hálózati kezelőfelület · Nincs felhőkapcsolat':['Local network interface · No cloud connection','Lokale Netzwerkschnittstelle · Keine Cloud-Verbindung','Локальный сетевой интерфейс · Без облачного подключения']," +
          "'Kapcsolódva':['Connected','Verbunden','Подключено']," +
          "'A kapcsolat megszakadt: ':['Connection lost: ','Verbindung unterbrochen: ','Соединение потеряно: ']," +
          "'Fut':['Running','Läuft','Работает']," +
          "'Leállítás folyamatban':['Stopping','Wird gestoppt','Останавливается']," +
          "'Leállt':['Stopped','Gestoppt','Остановлен']," +
          "'Csatlakoztatva':['Connected','Verbunden','Подключено']," +
          "'Nincs csatlakoztatva':['Not connected','Nicht verbunden','Не подключено']," +
          "'Töltőn van':['Charging','Wird geladen','Заряжается']," +
          "'Merül':['Discharging','Entlädt sich','Разряжается']," +
          "'Nem érhető el':['Unavailable','Nicht verfügbar','Недоступно']," +
          "'A készülék nem szolgáltat adatot':['The device does not provide this data','Das Gerät stellt diese Daten nicht bereit','Устройство не предоставляет эти данные']," +
          "'Bekapcsolva':['Enabled','Aktiviert','Включено']," +
          "'Kikapcsolva':['Disabled','Deaktiviert','Выключено']," +
          "'Aktív':['Active','Aktiv','Активно']," +
          "'Nem aktív':['Inactive','Inaktiv','Неактивно']," +
          "'Kapuállomás eszköze':['Gateway device','Gateway-Gerät','Устройство шлюза']," +
          "'Gateway állapota':['Gateway status','Gateway-Status','Состояние шлюза']," +
          "'Akkumulátor töltöttsége':['Battery level','Akkuladestand','Уровень заряда']," +
          "'Akkumulátor hőmérséklete':['Battery temperature','Akkutemperatur','Температура аккумулятора']," +
          "'USB-rádió kapcsolat':['USB radio connection','USB-Funkverbindung','USB-соединение с радиостанцией']," +
          "'Háttérszolgáltatás':['Background service','Hintergrunddienst','Фоновая служба']," +
          "'Alkalmazás verziója':['Application version','App-Version','Версия приложения']," +
          "'Utoljára frissítve: ':['Last updated: ','Zuletzt aktualisiert: ','Последнее обновление: ']," +
          "\'Élő frissítés: BE\':[\'Live refresh: ON\',\'Live-Aktualisierung: EIN\',\'Обновление в реальном времени: ВКЛ\']," +
          "\'Élő frissítés: KI\':[\'Live refresh: OFF\',\'Live-Aktualisierung: AUS\',\'Обновление в реальном времени: ВЫКЛ\']," +
          "'Nincs találat.':['No results.','Keine Treffer.','Ничего не найдено.']," +
          "'Biztosan leállítod az Orfeusz Gateway-t? A rádiós kapcsolat megszakad.':['Are you sure you want to stop Orfeusz Gateway? The radio connection will be lost.','Möchtest du Orfeusz Gateway wirklich stoppen? Die Funkverbindung wird getrennt.','Вы действительно хотите остановить Orfeusz Gateway? Радиосоединение будет потеряно.']," +
          "'USB Engine újraindítás elindítva.':['USB Engine restart started.','Neustart der USB-Engine gestartet.','Перезапуск USB Engine начат.']," +
          "'A Gateway leállítása elindult.':['Gateway shutdown started.','Das Herunterfahren des Gateways wurde gestartet.','Остановка шлюза начата.']," +
          "'Ismeretlen vagy nem engedélyezett parancs.':['Unknown or unauthorized command.','Unbekannter oder nicht autorisierter Befehl.','Неизвестная или неразрешенная команда.']," +
          "'A kapuállomás hálózati jelerőssége':['Gateway network signal strength','Netzwerksignalstärke der Gateway-Station','Уровень сигнала сети шлюза']," +
          "'Gyenge a kapuállomás hálózati jele. Keress jobb elhelyezést, és ne zárd a kapuállomást fém dobozba.':['The gateway network signal is weak. Find a better location and do not enclose the gateway in a metal box.','Das Netzwerksignal des Gateways ist schwach. Suche einen besseren Standort und schließe das Gateway nicht in einem Metallgehäuse ein.','Сигнал сети шлюза слабый. Найдите другое место и не помещайте шлюз в металлический корпус.']," +
          "'BLE újraindítás':['Restart BLE','BLE neu starten','Перезапустить BLE']," +
          "'BLE-UART állapot':['BLE-UART status','BLE-UART-Status','Состояние BLE-UART']," +
          "'BLE eszköz jele':['BLE device signal','BLE-Gerätesignal','Сигнал BLE-устройства']," +
          "'Erős':['Strong','Stark','Сильный']," +
          "'Közepes':['Medium','Mittel','Средний']," +
          "'Gyenge':['Weak','Schwach','Слабый']," +
          "'Nem elérhető':['Unavailable','Nicht verfügbar','Недоступно']," +
          "'Mobilhálózat':['Mobile network','Mobilfunknetz','Мобильная сеть'],'Saját Roger WAV':['Custom Roger WAV','Eigene Roger-WAV-Datei','Собственный WAV Roger'],'Nincs saját WAV feltöltve.':['No custom WAV uploaded.','Keine eigene WAV-Datei hochgeladen.','Собственный WAV не загружен.'],'Feltöltött fájl: ':['Uploaded file: ','Hochgeladene Datei: ','Загруженный файл: '],'Kiválasztott fájl: ':['Selected file: ','Ausgewählte Datei: ','Выбранный файл: '],'WAV feltöltése (max. 1 MB)':['Upload WAV (max. 1 MB)','WAV hochladen (max. 1 MB)','Загрузить WAV (макс. 1 МБ)'],'Saját WAV törlése':['Delete custom WAV','Eigene WAV-Datei löschen','Удалить собственный WAV'],'Válassz egy WAV-fájlt.':['Select a WAV file.','Wähle eine WAV-Datei aus.','Выберите WAV-файл.'],'A fájlnak .wav kiterjesztésűnek kell lennie.':['The file must have a .wav extension.','Die Datei muss die Endung .wav haben.','Файл должен иметь расширение .wav.'],'A WAV fájl legfeljebb 1 MB lehet.':['The WAV file must be no larger than 1 MB.','Die WAV-Datei darf höchstens 1 MB groß sein.','Размер WAV-файла не должен превышать 1 МБ.'],'Roger hang meghallgatása':['Preview Roger tone','Roger-Ton anhören','Прослушать сигнал Roger'],'Visszacsapás hangjának meghallgatása':['Preview confirmation tone','Bestätigungston anhören','Прослушать сигнал подтверждения'],'06 – Saját WAV':['06 – Custom WAV','06 – Eigene WAV','06 – Собственный WAV'],'Nincs feltöltve':['not uploaded','nicht hochgeladen','не загружен'],'▶ Roger hang meghallgatása':['▶ Preview Roger tone','▶ Roger-Ton anhören','▶ Прослушать сигнал Roger'],'▶ Visszacsapás hangjának meghallgatása':['▶ Preview confirmation tone','▶ Bestätigungston anhören','▶ Прослушать сигнал подтверждения'],'Biztosan törlöd a Gateway saját WAV-fájlját?':['Are you sure you want to delete the Gateway custom WAV file?','Möchtest du die eigene WAV-Datei des Gateways wirklich löschen?','Вы действительно хотите удалить собственный WAV-файл шлюза?']};function tr(s){if(UI_LANG==='hu')return s;let a=I18N[s];return a?a[UI_LANG==='en'?0:UI_LANG==='de'?1:2]:s}function applyLanguage(){if(UI_LANG==='hu')return;document.documentElement.lang=UI_LANG;const w=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);let n;while(n=w.nextNode()){let raw=n.nodeValue,trim=raw.trim();if(trim&&I18N[trim])n.nodeValue=raw.replace(trim,tr(trim))}document.querySelectorAll('[placeholder]').forEach(e=>{let v=e.getAttribute('placeholder');if(I18N[v])e.setAttribute('placeholder',tr(v))});document.title=tr('Orfeusz Gateway – Remote')}let connected=false,rawLogs='';const $=id=>document.getElementById(id);applyLanguage();"
          + "async function api(path,opts={}){opts.headers=opts.headers||{};let r=await fetch(path,opts);if(!r.ok){let t=await r.text();throw Error(t||('HTTP '+r.status))}return r}"
          + "function setConnected(v){connected=v;$('liveDot').className=v?'dot live':'dot';$('liveState').textContent=v?'Kapcsolódva':'Nincs kapcsolat'}async function loadAll(){try{let r=await api('/api/status');renderStatus(await r.json());setConnected(true);$('connectCard').style.display='none';document.body.style.visibility='visible';await loadLogs();await loadRemoteSettings()}catch(e){setConnected(false)}}loadAll();"
          + "function esc(s){return s.split('&').join('&amp;').split('<').join('&lt;').split('>').join('&gt;')}function stat(label,value,cls){return '<div class=stat><small>'+label+'</small><strong class='+(cls||'')+'>'+value+'</strong></div>'}function statAction(label,value,cls,action){return '<button type=button class=stat stat-action data-action='+action+'><small>'+label+'</small><strong class='+(cls||'')+'>'+value+'</strong><span class=stat-hint>Megnyitás / vezérlés ›</span></button>'}function handleStatusAction(e){let b=e.target.closest('[data-action]');if(!b)return;let j=window.ogLastStatus||{};switch(b.dataset.action){case 'android':showAndroidDetails();break;case 'usbRestart':cmd('usb_restart');break;case 'bleRestart':cmd('ble_restart');break;case 'weatherToggle':toggleStatusSetting('weatherEnabled',!!j.weatherEnabled);break;case 'stationToggle':toggleStatusSetting('stationIdEnabled',!!j.stationIdEnabled);break;case 'rogerToggle':toggleStatusSetting('rogerEnabled',!!j.rogerEnabled);break}}document.addEventListener('click',handleStatusAction);async function toggleStatusSetting(key,current){try{let r=await api('/api/settings',{method:'POST',body:'key='+encodeURIComponent(key)+'&value='+encodeURIComponent(String(!current))});let j=await r.json();if(!r.ok||j.error)throw new Error(j.error||'A módosítás nem sikerült');await loadStatus();$('msg').textContent=j.result||'Beállítás módosítva.'}catch(e){$('msg').textContent='Módosítási hiba: '+e.message}}function showAndroidDetails(){let j=window.ogLastStatus||{};alert('Android eszköz adatai\\n\\nEszköz: '+(j.deviceName||'–')+'\\nGateway alkalmazás: '+(j.appVersion||'–')+'\\nAkkumulátor: '+(j.batteryPercent>=0?j.batteryPercent+'%':'–')+'\\nHőmérséklet: '+(typeof j.deviceTemperatureC==='number'?j.deviceTemperatureC+' °C':'–')+'\\nGateway üzemidő: '+(j.gatewayUptime||'–'))}function renderStatus(j){window.ogLastStatus=j;if(j.uiLanguage&&j.uiLanguage!==UI_LANG){location.reload();return}let gw=j.gateway==='running'?tr('Fut'):(j.gateway==='stopping'?tr('Leállítás folyamatban'):tr('Leállt'));let usb=j.usbConnected?tr('Csatlakoztatva'):tr('Nincs csatlakoztatva');let ble=j.bleConnected?tr('Csatlakoztatva'):tr('Nincs csatlakoztatva');$('bleRestartBtn').style.display=j.bleConnected?'inline-block':'none';let signalColor=j.networkSignalLevel==='strong'?'#61d995':(j.networkSignalLevel==='medium'?'#ffd166':(j.networkSignalLevel==='weak'?'#ff7777':'#aaa'));$('networkSignal').textContent=(j.networkTransport==='WIFI'?'Wi-Fi':(j.networkTransport==='MOBIL'?tr('Mobilhálózat'):j.networkTransport))+' – '+tr(j.networkSignalLabel||'Nem elérhető');$('networkSignal').style.color=signalColor;$('networkWarning').style.display=j.networkSignalLevel==='weak'?'block':'none';let bat=j.batteryPercent>=0?j.batteryPercent+'% · '+(j.batteryCharging?tr('Töltőn van'):tr('Merül')):tr('Nem érhető el');let temp=(typeof j.deviceTemperatureC==='number'&&isFinite(j.deviceTemperatureC))?j.deviceTemperatureC.toFixed(1)+' °C':tr('A készülék nem szolgáltat adatot');let weather=j.weatherEnabled?tr('Bekapcsolva'):tr('Kikapcsolva');let service=j.gatewayServiceRunning?tr('Aktív'):tr('Nem aktív');let gatewayUptime=esc(j.gatewayUptime||'–');let usbUptime=esc(j.usbUptime||'–');$('status').innerHTML=statAction(tr('Kapuállomás eszköze'),esc(j.deviceName||'Android készülék'),'','android')+stat(tr('Gateway állapota'),gw,j.gateway==='running'?'good':'warn')+stat('Üzemmód',esc(j.gatewayMode||'ZELLO GATEWAY AKTÍV'),'')+stat(tr('Gateway üzemidő'),gatewayUptime,'')+stat(tr('USB-adapter üzemidő'),usbUptime,'')+stat(tr('Akkumulátor töltöttsége'),bat,j.batteryCharging?'good':'')+stat(tr('Akkumulátor hőmérséklete'),temp,'')+statAction(tr('USB-rádió kapcsolat'),usb,j.usbConnected?'good':'warn' ,'usbRestart')+stat(tr('Háttérszolgáltatás'),service,j.gatewayServiceRunning?'good':'warn')+statAction(tr('Időjárás-felolvasás'),weather,j.weatherEnabled?'good':'' ,'weatherToggle')+stat(tr('Alkalmazás verziója'),esc(j.appVersion),'');let lastUsb=esc(j.usbLastEvent||'–');let backend=esc(j.uartBackend||'–');let txIn=j.zelloMessageIn?tr('Aktív'):tr('Inaktív');let txOut=j.zelloMessageOut?tr('Aktív'):tr('Inaktív');$('radioStatus').innerHTML=statAction('UART / USB backend',backend,'' ,'usbRestart')+statAction('BLE-UART állapot',ble,j.bleConnected?'good':'warn' ,'bleRestart')+statAction('BLE eszköz jele',j.bleConnected?(j.bleSignalLabel||'Nem elérhető'):'–',j.bleSignalLevel==='strong'?'good':(j.bleSignalLevel==='weak'?'warn':'') ,'bleRestart')+stat('USB csatlakozások',String(j.usbConnects??0),'')+stat('USB leválasztások',String(j.usbDisconnects??0),'')+stat('USB hibák',String(j.usbErrors??0),j.usbErrors>0?'warn':'good')+stat('Utolsó USB-esemény',lastUsb,'')+stat('Zello vételi állapot',txIn,j.zelloMessageIn?'good':'')+stat('Zello adási állapot',txOut,j.zelloMessageOut?'good':'');let ttsState=j.ttsActive?'Felolvasás folyamatban':((j.weatherEnabled||j.stationIdEnabled)?'Engedélyezve · várakozik':'Kikapcsolva');let ttsAt=j.lastTtsEventAt?new Date(j.lastTtsEventAt).toLocaleString():'Még nem volt';let radioAt=j.lastRadioTxAt?new Date(j.lastRadioTxAt).toLocaleString():'Nincs adat';let nextAt=j.nextAnnouncementAt?new Date(j.nextAnnouncementAt).toLocaleString():'Nincs ütemezett bemondás';$('ttsStatus').innerHTML=stat('TTS állapot',ttsState,j.ttsActive?'good':'')+stat('Időjárás-bemondás',j.weatherEnabled?'BE':'KI',j.weatherEnabled?'good':'')+statAction('Station ID',j.stationIdEnabled?'BE':'KI',j.stationIdEnabled?'good':'' ,'stationToggle')+statAction('Roger',j.rogerEnabled?'BE':'KI',j.rogerEnabled?'good':'' ,'rogerToggle')+stat('Utolsó TTS-esemény',ttsAt,'')+stat('TTS esemény',esc(j.lastTtsEvent||'–'),'')+stat('Utolsó rádiós adás',radioAt,'')+stat('Következő becsült bemondás',nextAt,'');$('lastUpdate').textContent=tr('Utoljára frissítve: ')+new Date().toLocaleTimeString()+' · '+(liveRefreshEnabled?'1 s':'30 s')}async function loadStatus(){try{let r=await api('/api/status');renderStatus(await r.json());setConnected(true)}catch(e){setConnected(false)}}async function loadLogs(){try{let r=await api('/api/logs');rawLogs=await r.text();filterLogs()}catch(e){$('logs').textContent=e.message;setConnected(false)}}let activeLogTab='gateway';function setLogTab(tab){activeLogTab=tab;$('tabTts').classList.toggle('active',tab==='tts');$('tabGateway').classList.toggle('active',tab==='gateway');$('tabPapagaj').classList.toggle('active',tab==='papagaj');$('tabRemote').classList.toggle('active',tab==='remote');filterLogs()}function isLogError(line){return /\\b(error|exception|fatal|hiba|failed|failure|crash|sikertelen|unsuccessful)\\b/i.test(line)||/\\[[^\\]]*(?:HIBA|ERROR|FATAL)[^\\]]*\\]/i.test(line)||/nem található|nem sikerült|nem érhető el|megszakadt|hiba történt/i.test(line)}function isLogWarning(line){return /\\b(warn|warning|figyelmeztetés)\\b/i.test(line)||/\\[WARN\\]/i.test(line)}function isTtsLog(line){return /\\[(?:TTS|STATION-ID|WEATHER|ROGER|HOST-PING)(?:-[^\\]]*)?\\]/i.test(line)}function isPapagajLog(line){return /\\[PAPAGAJ(?:-[^\\]]*)?\\]/i.test(line)}function isRemoteLog(line){return /\\[(?:REMOTE|REMOTE-[^\\]]+)\\]/i.test(line)}function filterLogs(){let q=$('logFilter').value.toLowerCase();let all=rawLogs.split('\\n').map(x=>x.replace(/\\r$/,'')).filter(x=>x.trim());let categorized=all.filter(x=>activeLogTab==='remote'?isRemoteLog(x):(activeLogTab==='papagaj'?isPapagajLog(x):(activeLogTab==='tts'?(!isPapagajLog(x)&&isTtsLog(x)):(!isRemoteLog(x)&&!isPapagajLog(x)&&!isTtsLog(x)))));let shown=(q?categorized.filter(x=>x.toLowerCase().includes(q)):categorized).reverse();$('logs').innerHTML=shown.map(x=>{let k=isLogError(x)?'error':(isLogWarning(x)?'warn':'');return '<div class=\"logline '+k+'\">'+esc(x)+'</div>'}).join('')||'Nincs találat.';$('logCount').textContent=shown.length+' / '+categorized.length+' sor'}async function cmd(c){try{let r=await api('/api/command',{method:'POST',body:'command='+encodeURIComponent(c)});let j=await r.json();$('msg').textContent=j.result;await loadStatus()}catch(e){$('msg').textContent=e.message}}async function stopGateway(){if(!confirm('Biztosan leállítod az Orfeusz Gateway-t? A rádiós kapcsolat megszakad.'))return;try{let r=await api('/api/command',{method:'POST',body:'command=gateway_stop'});let j=await r.json();$('msg').textContent=j.result;setConnected(false)}catch(e){$('msg').textContent=e.message}}function setSettingsTab(tab){let vox=tab==='vox';$('settingsGeneral').style.display=vox?'none':'block';$('settingsVox').style.display=vox?'block':'none';$('settingsTabGeneral').classList.toggle('active',!vox);$('settingsTabVox').classList.toggle('active',vox);if(vox)loadRemoteSettings()}function updateVoxPilotLabel(){$('voxPilotValue').textContent=$('voxPilotVolume').value+'%'}function updateVoxSensitivityLabel(){$('voxSensitivityValue').textContent=$('voxSensitivity').value+'/10'}function updateVoxTimeoutLabel(){$('voxTimeoutValue').textContent=$('voxTimeout').value+' ms'}async function saveVoxSetting(key,id,msgId){try{let value=$(id).value;let r=await api('/api/settings',{method:'POST',body:'key='+encodeURIComponent(key)+'&value='+encodeURIComponent(value)});let j=await r.json();$(msgId).textContent=j.result||'Mentve.'}catch(e){$(msgId).textContent='Mentési hiba: '+e.message}}async function loadRemoteSettings(){try{let r=await api('/api/settings');let s=await r.json();let customAvailable=!!s.customRogerAvailable;let customLabel=tr('06 – Saját WAV')+(customAvailable?(' ('+(s.customRogerName||'custom_roger.wav')+')'):(' ('+tr('Nincs feltöltve')+')'));['rgrTone','rfConfirmTone'].forEach(id=>{let el=$(id);if(el&&el.options.length>5){el.options[5].textContent=customLabel;el.options[5].disabled=!customAvailable}});if($('customRogerInfo'))$('customRogerInfo').textContent=customAvailable?tr('Feltöltött fájl: ')+(s.customRogerName||'custom_roger.wav'):tr('Nincs saját WAV feltöltve.');if($('customRogerDeleteBtn'))$('customRogerDeleteBtn').disabled=!customAvailable;if(document.activeElement!==$('rgrEnabled'))$('rgrEnabled').checked=!!s.rogerEnabled;if(document.activeElement!==$('rgrTone'))$('rgrTone').value=String(!customAvailable&&s.rogerTone===5?1:(s.rogerTone||0));if(document.activeElement!==$('gatewayScheduleEnabled'))$('gatewayScheduleEnabled').checked=!!s.gatewayScheduleEnabled;if(document.activeElement!==$('gatewayScheduleStart'))$('gatewayScheduleStart').value=s.gatewayScheduleStart||'22:00';if(document.activeElement!==$('gatewayScheduleEnd'))$('gatewayScheduleEnd').value=s.gatewayScheduleEnd||'06:00';if(document.activeElement!==$('weatherEnabled'))$('weatherEnabled').checked=!!s.weatherEnabled;if(document.activeElement!==$('stationEnabled'))$('stationEnabled').checked=!!s.stationIdEnabled;if(document.activeElement!==$('stationText'))$('stationText').value=s.stationIdText||'';if($('rfConfirmEnabled')&&document.activeElement!==$('rfConfirmEnabled'))$('rfConfirmEnabled').checked=!!s.radioToZelloConfirmEnabled;if($('rfConfirmTone')&&document.activeElement!==$('rfConfirmTone'))$('rfConfirmTone').value=String(!customAvailable&&s.radioToZelloConfirmTone===5?1:(s.radioToZelloConfirmTone??1));if(document.activeElement!==$('remoteVolume')){$('remoteVolume').value=String(s.volumeLevel??5);updateRemoteVolumeLabel();}if(document.activeElement!==$('trillaVolume')){$('trillaVolume').value=String(s.trillaVolumePercent??100);updateTrillaVolumeLabel();}if($('voxPilotVolume')&&document.activeElement!==$('voxPilotVolume')){$('voxPilotVolume').value=String(s.voxVolumePercent??5);updateVoxPilotLabel()}if($('voxSensitivity')&&document.activeElement!==$('voxSensitivity')){$('voxSensitivity').value=String(s.voxSensitivity??5);updateVoxSensitivityLabel()}if($('voxTimeout')&&document.activeElement!==$('voxTimeout')){$('voxTimeout').value=String(s.voxTimeoutMs??600);updateVoxTimeoutLabel()}if($('voxModeState'))$('voxModeState').textContent=s.voxHoldEnabled?'Bekapcsolva':'Kikapcsolva';$('settingsMsg').textContent='Beállítások betöltve.'}catch(e){$('settingsMsg').textContent='Nem sikerült betölteni: '+e.message}}async function previewTone(selectId){try{let audio=$('rogerPreview');audio.pause();audio.currentTime=0;audio.src='/roger/'+$(selectId).value+'.wav?preview='+Date.now();await audio.play()}catch(e){$('settingsMsg').textContent='A hang nem játszható le: '+e.message}}function previewRogerTone(){return previewTone('rgrTone')}function previewRadioToZelloTone(){return previewTone('rfConfirmTone')}function showSelectedRogerFileName(){let file=$('customRogerFile').files[0];if(file)$('customRogerInfo').textContent=tr('Kiválasztott fájl: ')+file.name;else loadRemoteSettings()}async function uploadCustomRogerWav(){try{let file=$('customRogerFile').files[0];if(!file){$('settingsMsg').textContent=tr('Válassz egy WAV-fájlt.');return}if(!file.name.toLowerCase().endsWith('.wav')){ $('settingsMsg').textContent=tr('A fájlnak .wav kiterjesztésűnek kell lennie.');return}if(file.size>1048576){$('settingsMsg').textContent=tr('A WAV fájl legfeljebb 1 MB lehet.');return}let r=await api('/api/roger/custom-wav',{method:'POST',headers:{'Content-Type':'audio/wav','X-File-Name':encodeURIComponent(file.name)},body:file});let j=await r.json();$('customRogerFile').value='';await loadRemoteSettings();$('settingsMsg').textContent=j.result||'WAV feltöltve.'}catch(e){$('settingsMsg').textContent='WAV-feltöltési hiba: '+e.message}}async function deleteCustomRogerWav(){if(!confirm(tr('Biztosan törlöd a Gateway saját WAV-fájlját?')))return;try{let r=await api('/api/roger/custom-wav',{method:'DELETE'});let j=await r.json();await loadRemoteSettings();$('settingsMsg').textContent=j.result||'Saját WAV törölve.'}catch(e){$('settingsMsg').textContent='WAV-törlési hiba: '+e.message}}let remoteSettingSaveQueue=Promise.resolve();async function saveRemoteSetting(key,elementId){const el=$(elementId);if(!el)return;let value=el.type==='checkbox'?el.checked:el.value;if(key==='gatewayScheduleStart'||key==='gatewayScheduleEnd'){const other=$(key==='gatewayScheduleStart'?'gatewayScheduleEnd':'gatewayScheduleStart').value;if(!/^([01]\\d|2[0-3]):[0-5]\\d$/.test(value)||!/^([01]\\d|2[0-3]):[0-5]\\d$/.test(other)||value===other){$('settingsMsg').textContent='Adj meg két különböző, érvényes időpontot.';return}}if(key==='stationIdText'){value=String(value).trim();if($('stationEnabled').checked&&!value){$('settingsMsg').textContent='Bekapcsolt állomásazonosítóhoz a szöveg nem lehet üres.';return}if(value.length>160){$('settingsMsg').textContent='A szöveg legfeljebb 160 karakter lehet.';return}}remoteSettingSaveQueue=remoteSettingSaveQueue.then(async()=>{try{$('settingsMsg').textContent='Mentés…';const r=await api('/api/settings',{method:'POST',body:'key='+encodeURIComponent(key)+'&value='+encodeURIComponent(String(value))});const j=await r.json();if(!r.ok||j.error)throw new Error(j.error||'A mentés nem sikerült.');$('settingsMsg').textContent=j.result||'Automatikusan mentve.'}catch(e){$('settingsMsg').textContent='Mentési hiba: '+e.message}});return remoteSettingSaveQueue}let livePollBusy=false,liveRefreshEnabled=false,lastRemotePollAt=0;try{liveRefreshEnabled=localStorage.getItem('ogRemoteLiveRefresh')==='1'}catch(e){}function updateLiveRefreshButton(){let b=$('liveRefreshBtn');if(!b)return;b.textContent=tr(liveRefreshEnabled?'Élő frissítés: BE':'Élő frissítés: KI');b.classList.toggle('active',liveRefreshEnabled)}function toggleLiveRefresh(){liveRefreshEnabled=!liveRefreshEnabled;try{localStorage.setItem('ogRemoteLiveRefresh',liveRefreshEnabled?'1':'0')}catch(e){}lastRemotePollAt=0;updateLiveRefreshButton();refreshWholeRemote()}async function refreshWholeRemote(){if(!connected||document.visibilityState!=='visible'||livePollBusy)return;livePollBusy=true;lastRemotePollAt=Date.now();try{await loadStatus();if(connected)await loadLogs();if(connected&&document.activeElement!==$('rgrEnabled')&&document.activeElement!==$('rgrTone')&&document.activeElement!==$('weatherEnabled')&&document.activeElement!==$('stationEnabled')&&document.activeElement!==$('stationText')&&document.activeElement!==$('remoteVolume')&&document.activeElement!==$('voxPilotVolume')&&document.activeElement!==$('voxSensitivity')&&document.activeElement!==$('voxTimeout')&&document.activeElement!==$('rfConfirmEnabled')&&document.activeElement!==$('rfConfirmTone'))await loadRemoteSettings();}finally{livePollBusy=false}}setInterval(()=>{let interval=liveRefreshEnabled?1000:30000;if(Date.now()-lastRemotePollAt>=interval)refreshWholeRemote()},1000);document.addEventListener('visibilitychange',()=>{if(document.visibilityState==='visible')refreshWholeRemote()});updateLiveRefreshButton();function updateRemoteVolumeLabel(){$('remoteVolumeValue').textContent=$('remoteVolume').value+' / 10'}function updateTrillaVolumeLabel(){$('trillaVolumeValue').textContent=$('trillaVolume').value+'%'}async function saveTrillaVolume(){try{let v=$('trillaVolume').value;let r=await api('/api/settings',{method:'POST',body:'key=trillaVolumePercent&value='+encodeURIComponent(v)});let j=await r.json();if(!r.ok||j.error)throw new Error(j.error||'Mentési hiba');$('trillaVolumeMsg').textContent=j.result||'Trilla-hangerő mentve.'}catch(e){$('trillaVolumeMsg').textContent='Mentési hiba: '+e.message}}async function saveRemoteVolume(){try{let v=$('remoteVolume').value;let r=await api('/api/settings',{method:'POST',body:'key=volumeLevel&value='+encodeURIComponent(v)});let j=await r.json();$('volumeMsg').textContent=j.result||'Hangerő mentve.'}catch(e){$('volumeMsg').textContent='Hangerő mentése sikertelen: '+e.message}}function saveText(text,name){let b=new Blob([text],{type:'text/plain;charset=utf-8'}),u=URL.createObjectURL(b),a=document.createElement('a');a.href=u;a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(u),1000)}async function downloadLogs24h(){try{let r=await api('/api/logs');if(!r.ok)throw new Error('Letöltési hiba: '+r.status);saveText(await r.text(),'orfeusz-naplo-24ora.txt')}catch(e){$('msg').textContent=e.message}}async function downloadLogs14d(){try{let r=await api('/api/logs/14d');if(!r.ok)throw new Error('Letöltési hiba: '+r.status);saveText(await r.text(),'orfeusz-naplo-14nap.txt')}catch(e){$('msg').textContent=e.message}}async function downloadReport(){try{let r=await api('/api/report'),t=await r.text();if(navigator.share){try{await navigator.share({title:'Orfeusz hibajelentés',text:t});return}catch(e){}}saveText(t,'orfeusz-hibajelentes.txt')}catch(e){$('msg').textContent=e.message}}</script></body></html>";

    }



    private static String valueFromBody(String body, String key) {
        return valueFromEncoded(body, key);
    }

    private static String valueFromEncoded(String encoded, String key) {
        try {
            for (String part : encoded.split("&")) {
                String[] pair = part.split("=", 2);
                if (pair.length == 2 && key.equals(java.net.URLDecoder.decode(pair[0], "UTF-8")))
                    return java.net.URLDecoder.decode(pair[1], "UTF-8");
            }
        } catch (Exception ignored) { }
        return "";
    }

    private static String jsonEscape(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }

    private static String findLocalIpv4(Context context) {
        // Prefer Wi-Fi over VPN, mobile-data and virtual interfaces.
        try {
            String address = firstUsableIpv4(NetworkInterface.getByName("wlan0"));
            if (address != null) return address;
        } catch (Exception ignored) { }
        try {
            WifiManager wifi = (WifiManager) context.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            if (wifi != null) {
                String address = Formatter.formatIpAddress(wifi.getConnectionInfo().getIpAddress());
                if (address != null && !address.isEmpty() && !"0.0.0.0".equals(address)) return address;
            }
        } catch (Exception ignored) { }
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                String name = ni.getName() == null ? "" : ni.getName().toLowerCase(Locale.ROOT);
                if (name.startsWith("rmnet") || name.startsWith("tun") || name.startsWith("p2p")
                        || name.startsWith("dummy") || name.startsWith("lo")) continue;
                String address = firstUsableIpv4(ni);
                if (address != null) return address;
            }
        } catch (Exception ignored) { }
        return "IP-nem-elérhető";
    }

    private static String firstUsableIpv4(NetworkInterface ni) {
        try {
            if (ni == null || !ni.isUp() || ni.isLoopback()) return null;
            for (InetAddress address : Collections.list(ni.getInetAddresses())) {
                if (address instanceof Inet4Address && !address.isLoopbackAddress()
                        && address.isSiteLocalAddress()) {
                    String host = address.getHostAddress();
                    if (host != null && !host.startsWith("169.254.") && !"0.0.0.0".equals(host)) return host;
                }
            }
        } catch (Exception ignored) { }
        return null;
    }
}
