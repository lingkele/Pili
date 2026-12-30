package com.pilil.app;

import android.content.Context;
import android.util.Log;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.json.JSONObject;

/* JADX INFO: loaded from: classes.dex */
public class LocalServer implements Runnable {
    private static final String ROOT = "web";
    private final Bili bili;
    private final Context ctx;
    private ServerSocket socket;
    private volatile boolean running = true;
    private int port = 0;

    public LocalServer(Context context) {
        Context applicationContext = context.getApplicationContext();
        this.ctx = applicationContext;
        this.bili = new Bili(applicationContext);
    }

    public int start() throws IOException {
        for (int i = 4173; i < 4190; i++) {
            try {
                this.socket = new ServerSocket(i, 50, InetAddress.getByName("127.0.0.1"));
                this.port = i;
                break;
            } catch (IOException unused) {
            }
        }
        if (this.socket == null) {
            throw new IOException("本地端口都被占用");
        }
        Thread thread = new Thread(this, "pili-http");
        thread.setDaemon(true);
        thread.start();
        final Bili bili = this.bili;
        Objects.requireNonNull(bili);
        new Thread(new Runnable() { // from class: com.pilil.app.LocalServer$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                bili.bootstrap();
            }
        }, "pili-bootstrap").start();
        return this.port;
    }

    public void stop() {
        this.running = false;
        try {
            ServerSocket serverSocket = this.socket;
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException unused) {
        }
    }

    @Override // java.lang.Runnable
    public void run() {
        while (this.running) {
            try {
                final Socket socketAccept = this.socket.accept();
                Thread thread = new Thread(() -> m0lambda$run$0$compililappLocalServer(socketAccept), "pili-req");
                thread.setDaemon(true);
                thread.start();
            } catch (IOException unused) {
                if (!this.running) {
                    return;
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX INFO: renamed from: handle, reason: merged with bridge method [inline-methods] */
    public void m0lambda$run$0$compililappLocalServer(Socket socket) {
        try {
            try {
                socket.setSoTimeout(30000);
                InputStream inputStream = socket.getInputStream();
                BufferedOutputStream bufferedOutputStream = new BufferedOutputStream(socket.getOutputStream(), 65536);
                String line = readLine(inputStream);
                if (line != null && !line.isEmpty()) {
                    String[] strArrSplit = line.split(" ");
                    if (strArrSplit.length < 2) {
                        if (socket != null) {
                            socket.close();
                            return;
                        }
                        return;
                    }
                    String str = strArrSplit[1];
                    int iIndexOf = str.indexOf(63);
                    String strSubstring = iIndexOf < 0 ? str : str.substring(0, iIndexOf);
                    Map<String, String> query = parseQuery(iIndexOf < 0 ? "" : str.substring(iIndexOf + 1));
                    HashMap map = new HashMap();
                    while (true) {
                        String line2 = readLine(inputStream);
                        if (line2 == null || line2.isEmpty()) {
                            break;
                        }
                        int iIndexOf2 = line2.indexOf(58);
                        if (iIndexOf2 > 0) {
                            map.put(line2.substring(0, iIndexOf2).trim().toLowerCase(Locale.US), line2.substring(iIndexOf2 + 1).trim());
                        }
                    }
                    if ("/api/stream".equals(strSubstring)) {
                        stream(bufferedOutputStream, query.get("u"), (String) map.get("range"));
                    } else if (strSubstring.startsWith("/api/")) {
                        api(bufferedOutputStream, strSubstring, query);
                    } else {
                        staticFile(bufferedOutputStream, strSubstring);
                    }
                    bufferedOutputStream.flush();
                    if (socket != null) {
                        socket.close();
                        return;
                    }
                    return;
                }
                if (socket != null) {
                    socket.close();
                }
            } catch (Throwable th) {
                if (socket != null) {
                    try {
                        socket.close();
                    } catch (Throwable th2) {
                        th.addSuppressed(th2);
                    }
                }
                throw th;
            }
        } catch (Exception unused) {
        }
    }

    /* JADX WARN: Code duplicated, block: B:54:0x00be  */
    private void api(OutputStream outputStream, String str, Map<String, String> map) throws Exception {
        JSONObject jSONObjectHome;
        try {
            switch (str) {
                case "/api/home":
                    jSONObjectHome = this.bili.home(clamp(map.get("ps"), 20, 30), idxOf(map.get("idx")), map.containsKey("refresh"));
                    break;
                case "/api/rank":
                    jSONObjectHome = this.bili.rank(nz(map.get("rid"), "0"));
                    break;
                case "/api/search":
                    jSONObjectHome = this.bili.search(nz(map.get("q"), ""), clamp(map.get("page"), 1, 99));
                    break;
                case "/api/view":
                    jSONObjectHome = this.bili.view(nz(map.get("bvid"), ""));
                    break;
                case "/api/playurl":
                    jSONObjectHome = this.bili.playurl(nz(map.get("bvid"), ""), nz(map.get("cid"), ""), nz(map.get("qn"), ""));
                    break;
                case "/api/related":
                    jSONObjectHome = this.bili.related(nz(map.get("bvid"), ""));
                    break;
                case "/api/replies":
                    jSONObjectHome = this.bili.replies(nz(map.get("bvid"), ""), clamp(map.get("sort"), 2, 2), nz(map.get("offset"), ""));
                    break;
                case "/api/reply/sub":
                    jSONObjectHome = this.bili.replySub(nz(map.get("bvid"), ""), nz(map.get("root"), ""), clamp(map.get("pn"), 1, 99));
                    break;
                case "/api/danmaku":
                    jSONObjectHome = this.bili.danmaku(nz(map.get("cid"), ""));
                    break;
                case "/api/me":
                    jSONObjectHome = this.bili.me();
                    break;
                case "/api/upstat":
                    jSONObjectHome = this.bili.upstat(nz(map.get("mid"), ""));
                    break;
                case "/api/feed":
                    jSONObjectHome = this.bili.feed(nz(map.get("offset"), ""));
                    break;
                case "/api/login/qr":
                    jSONObjectHome = this.bili.loginQr();
                    break;
                case "/api/login/poll":
                    jSONObjectHome = this.bili.loginPoll(nz(map.get("key"), ""));
                    break;
                case "/api/logout":
                    jSONObjectHome = this.bili.logout();
                    break;
                case "/api/img":
                    Bili.Raw rawImage = this.bili.image(nz(map.get("u"), ""));
                    send(outputStream, 200, rawImage.ctype, rawImage.body, "public, max-age=86400");
                    return;
                default:
                    sendJson(outputStream, 404, new JSONObject().put("error", "未知接口"));
                    return;
            }
            sendJson(outputStream, 200, jSONObjectHome);
        } catch (Bili.ApiException e) {
            sendJson(outputStream, 502, new JSONObject().put("error", e.getMessage() == null ? "上游错误" : e.getMessage()));
        } catch (Exception e2) {
            sendJson(outputStream, 502, new JSONObject().put("error", e2.getClass().getSimpleName() + ": " + e2.getMessage()));
        }
    }

    private void stream(OutputStream outputStream, String str, String str2) throws Exception {
        if (str == null || str.isEmpty()) {
            sendJson(outputStream, 400, new JSONObject().put("error", "缺少视频地址"));
            return;
        }
        HttpURLConnection httpURLConnection = null;
        try {
            HttpURLConnection httpURLConnectionOpenStream = this.bili.openStream(str, str2);
            int responseCode = httpURLConnectionOpenStream.getResponseCode();
            if (responseCode >= 400) {
                String strSubstring = "";
                try {
                    InputStream errorStream = httpURLConnectionOpenStream.getErrorStream();
                    if (errorStream != null) {
                        String str3 = new String(Bili.readAll(errorStream), StandardCharsets.UTF_8);
                        try {
                            strSubstring = str3.length() > 300 ? str3.substring(0, 300) : str3;
                        } catch (Exception unused) {
                        }
                    }
                } catch (Exception unused2) {
                }
                Log.w("pili-stream", "upstream " + responseCode + " msg=" + strSubstring + " url=" + str);
                StringBuilder sb = new StringBuilder("upstream ");
                sb.append(responseCode);
                sb.append(" ");
                sb.append(strSubstring);
                send(outputStream, 502, "text/plain; charset=utf-8", sb.toString().getBytes(StandardCharsets.UTF_8), "no-store");
                if (httpURLConnectionOpenStream != null) {
                    httpURLConnectionOpenStream.disconnect();
                    return;
                }
                return;
            }
            String contentType = httpURLConnectionOpenStream.getContentType();
            long contentLengthLong = httpURLConnectionOpenStream.getContentLengthLong();
            String headerField = httpURLConnectionOpenStream.getHeaderField("Content-Range");
            String headerField2 = httpURLConnectionOpenStream.getHeaderField("Accept-Ranges");
            StringBuilder sb2 = new StringBuilder("HTTP/1.1 ");
            sb2.append(responseCode);
            sb2.append(responseCode == 206 ? " Partial Content" : " OK");
            sb2.append("\r\nContent-Type: ");
            if (contentType == null) {
                contentType = "video/mp4";
            }
            sb2.append(contentType);
            sb2.append("\r\n");
            if (contentLengthLong >= 0) {
                sb2.append("Content-Length: ");
                sb2.append(contentLengthLong);
                sb2.append("\r\n");
            }
            if (headerField != null) {
                sb2.append("Content-Range: ");
                sb2.append(headerField);
                sb2.append("\r\n");
            }
            if (headerField2 != null) {
                sb2.append("Accept-Ranges: ");
                sb2.append(headerField2);
                sb2.append("\r\n");
            }
            sb2.append("Cache-Control: no-store\r\nConnection: close\r\n\r\n");
            outputStream.write(sb2.toString().getBytes(StandardCharsets.UTF_8));
            InputStream inputStream = httpURLConnectionOpenStream.getInputStream();
            byte[] bArr = new byte[65536];
            while (true) {
                int i = inputStream.read(bArr);
                if (i <= 0) {
                    break;
                }
                outputStream.write(bArr, 0, i);
                outputStream.flush();
            }
            if (httpURLConnectionOpenStream != null) {
                httpURLConnectionOpenStream.disconnect();
            }
        } catch (Throwable th) {
            if (0 != 0) {
                httpURLConnection.disconnect();
            }
            throw th;
        }
    }

    private void staticFile(OutputStream outputStream, String str) throws IOException {
        if (str.isEmpty() || "/".equals(str)) {
            str = "/index.html";
        }
        String strDecode = Bili.decode(str);
        if (strDecode.contains("..")) {
            send(outputStream, 400, "text/plain", "bad path".getBytes(StandardCharsets.UTF_8), "no-store");
            return;
        }
        try {
            InputStream inputStreamOpen = this.ctx.getAssets().open(ROOT + strDecode);
            try {
                byte[] all = Bili.readAll(inputStreamOpen);
                String strMime = mime(strDecode);
                send(outputStream, 200, strMime, all, (strMime.startsWith("text/") || strDecode.endsWith(".js") || strDecode.endsWith(".json") || strDecode.endsWith(".css") || strDecode.endsWith(".webmanifest")) ? "no-cache, no-store, must-revalidate" : "public, max-age=3600");
                if (inputStreamOpen != null) {
                    inputStreamOpen.close();
                }
            } catch (Throwable th) {
                if (inputStreamOpen != null) {
                    try {
                        inputStreamOpen.close();
                    } catch (Throwable th2) {
                        th.addSuppressed(th2);
                    }
                }
                throw th;
            }
        } catch (IOException unused) {
            send(outputStream, 404, "text/plain", new byte[0], "no-store");
        }
    }

    private static String mime(String str) {
        String lowerCase = str.toLowerCase(Locale.US);
        if (lowerCase.endsWith(".html")) {
            return "text/html; charset=utf-8";
        }
        if (lowerCase.endsWith(".css")) {
            return "text/css; charset=utf-8";
        }
        if (lowerCase.endsWith(".js")) {
            return "application/javascript; charset=utf-8";
        }
        if (lowerCase.endsWith(".json")) {
            return "application/json; charset=utf-8";
        }
        if (lowerCase.endsWith(".webmanifest")) {
            return "application/manifest+json";
        }
        if (lowerCase.endsWith(".png")) {
            return "image/png";
        }
        if (lowerCase.endsWith(".jpg") || lowerCase.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (lowerCase.endsWith(".svg")) {
            return "image/svg+xml";
        }
        if (lowerCase.endsWith(".mp4")) {
            return "video/mp4";
        }
        if (lowerCase.endsWith(".ico")) {
            return "image/x-icon";
        }
        return lowerCase.endsWith(".woff2") ? "font/woff2" : "application/octet-stream";
    }

    private static void sendJson(OutputStream outputStream, int i, JSONObject jSONObject) throws IOException {
        send(outputStream, i, "application/json; charset=utf-8", jSONObject.toString().getBytes(StandardCharsets.UTF_8), "no-store");
    }

    private static void send(OutputStream outputStream, int i, String str, byte[] bArr, String str2) throws IOException {
        String str3;
        if (i == 200) {
            str3 = "OK";
        } else if (i == 206) {
            str3 = "Partial Content";
        } else if (i == 400) {
            str3 = "Bad Request";
        } else {
            str3 = i == 404 ? "Not Found" : "Bad Gateway";
        }
        outputStream.write(("HTTP/1.1 " + i + " " + str3 + "\r\nContent-Type: " + str + "\r\nContent-Length: " + bArr.length + "\r\nCache-Control: " + str2 + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        outputStream.write(bArr);
    }

    private static int clamp(String str, int i, int i2) {
        try {
            return Math.max(1, Math.min(i2, Integer.parseInt(str)));
        } catch (Exception unused) {
            return i;
        }
    }

    private static int idxOf(String str) {
        try {
            return Math.max(0, Math.min(1000, Integer.parseInt(str)));
        } catch (Exception unused) {
            return 0;
        }
    }

    private static String nz(String str, String str2) {
        return (str == null || str.isEmpty()) ? str2 : str;
    }

    private static String readLine(InputStream inputStream) throws IOException {
        int i;
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        do {
            i = inputStream.read();
            if (i == -1 || i == 10) {
                break;
            }
            if (i != 13) {
                byteArrayOutputStream.write(i);
            }
        } while (byteArrayOutputStream.size() <= 8192);
        if (i == -1 && byteArrayOutputStream.size() == 0) {
            return null;
        }
        return byteArrayOutputStream.toString("UTF-8");
    }

    private static Map<String, String> parseQuery(String str) {
        HashMap map = new HashMap();
        if (str != null && !str.isEmpty()) {
            for (String str2 : str.split("&")) {
                int iIndexOf = str2.indexOf(61);
                map.put(Bili.decode(iIndexOf < 0 ? str2 : str2.substring(0, iIndexOf)), Bili.decode(iIndexOf < 0 ? "" : str2.substring(iIndexOf + 1)));
            }
        }
        return map;
    }
}
