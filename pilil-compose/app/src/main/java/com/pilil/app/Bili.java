package com.pilil.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.CookieHandler;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.CookieStore;
import java.net.HttpCookie;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Inflater;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: classes.dex */
public class Bili {
    static final String API = "https://api.bilibili.com";
    static final String HOME = "https://www.bilibili.com/";
    static final String PASSPORT = "https://passport.bilibili.com";
    static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36";
    private volatile boolean booted = false;
    final CookieManager cookies;
    private final Context ctx;
    private final SharedPreferences prefs;
    static final Set<String> KEEP = new HashSet(Arrays.asList("SESSDATA", "bili_jct", "DedeUserID", "DedeUserID__ckMd5", "sid"));
    static final List<String> IMG_HOSTS = Arrays.asList(".hdslb.com", ".bilibili.com", ".biliimg.com");
    static final List<String> STREAM_HOSTS = Arrays.asList(".bilivideo.com", ".hdslb.com", ".bilibili.com", ".akamaized.net", ".mcdn.bilivideo.cn");
    static final int[] MIXIN_TAB = {46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35, 27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13, 37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4, 22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52};
    private static final Map<String, Entry> CACHE = new HashMap();
    private static final Object CACHE_LOCK = new Object();

    public static class ApiException extends Exception {
        public ApiException(String str) {
            super(str);
        }
    }

    public static class Raw {
        public final byte[] body;
        public final String ctype;

        public Raw(byte[] bArr, String str) {
            this.body = bArr;
            this.ctype = str;
        }
    }

    private static final class Entry {
        final long expire;
        final Object value;

        Entry(Object obj, long j) {
            this.value = obj;
            this.expire = System.currentTimeMillis() + j;
        }

        boolean alive() {
            return System.currentTimeMillis() < this.expire;
        }
    }

    private static Object cacheGet(String str) {
        Object obj;
        synchronized (CACHE_LOCK) {
            Entry entry = CACHE.get(str);
            obj = (entry == null || !entry.alive()) ? null : entry.value;
        }
        return obj;
    }

    private static void cachePut(String str, Object obj, long j) {
        synchronized (CACHE_LOCK) {
            CACHE.put(str, new Entry(obj, j));
        }
    }

    public Bili(Context context) {
        Context applicationContext = context.getApplicationContext();
        this.ctx = applicationContext;
        this.prefs = applicationContext.getSharedPreferences("pili", 0);
        CookieManager cookieManager = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        this.cookies = cookieManager;
        CookieHandler.setDefault(cookieManager);
        load();
    }

    private void load() {
        String string = this.prefs.getString("session", "");
        if (string == null || string.isEmpty()) {
            return;
        }
        try {
            JSONObject jSONObject = new JSONObject(string);
            Iterator<String> itKeys = jSONObject.keys();
            while (itKeys.hasNext()) {
                String next = itKeys.next();
                if (KEEP.contains(next)) {
                    HttpCookie httpCookie = new HttpCookie(next, jSONObject.optString(next));
                    httpCookie.setDomain(".bilibili.com");
                    httpCookie.setPath("/");
                    this.cookies.getCookieStore().add(null, httpCookie);
                }
            }
        } catch (Exception unused) {
        }
    }

    void normalizeSession() {
        try {
            CookieStore cookieStore = this.cookies.getCookieStore();
            LinkedHashMap linkedHashMap = new LinkedHashMap();
            for (HttpCookie httpCookie : cookieStore.getCookies()) {
                if (KEEP.contains(httpCookie.getName()) && httpCookie.getValue() != null && !httpCookie.getValue().isEmpty()) {
                    linkedHashMap.put(httpCookie.getName(), httpCookie.getValue());
                }
            }
            if (linkedHashMap.isEmpty()) {
                return;
            }
            cookieStore.removeAll();
            for (Object item : linkedHashMap.entrySet()) {
                Map.Entry entry = (Map.Entry) item;
                HttpCookie httpCookie2 = new HttpCookie((String) entry.getKey(), (String) entry.getValue());
                httpCookie2.setDomain(".bilibili.com");
                httpCookie2.setPath("/");
                httpCookie2.setVersion(0);
                cookieStore.add(null, httpCookie2);
            }
        } catch (Exception unused) {
        }
    }

    void saveSession() {
        try {
            JSONObject jSONObject = new JSONObject();
            for (HttpCookie httpCookie : this.cookies.getCookieStore().getCookies()) {
                if (KEEP.contains(httpCookie.getName()) && httpCookie.getValue() != null && !httpCookie.getValue().isEmpty()) {
                    jSONObject.put(httpCookie.getName(), httpCookie.getValue());
                }
            }
            this.prefs.edit().putString("session", jSONObject.toString()).apply();
        } catch (Exception unused) {
        }
    }

    boolean hasLogin() {
        for (HttpCookie httpCookie : this.cookies.getCookieStore().getCookies()) {
            if ("SESSDATA".equals(httpCookie.getName()) && httpCookie.getValue() != null && !httpCookie.getValue().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    void clearSession() {
        this.cookies.getCookieStore().removeAll();
        this.prefs.edit().remove("session").apply();
        this.booted = false;
    }

    private HttpURLConnection open(String str, String str2, String str3, int i) throws IOException {
        HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str).openConnection();
        httpURLConnection.setInstanceFollowRedirects(true);
        httpURLConnection.setConnectTimeout(10000);
        httpURLConnection.setReadTimeout(i * 1000);
        httpURLConnection.setUseCaches(false);
        httpURLConnection.setRequestProperty("User-Agent", UA);
        if (str2 == null) {
            str2 = HOME;
        }
        httpURLConnection.setRequestProperty("Referer", str2);
        httpURLConnection.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9");
        if (str3 != null) {
            httpURLConnection.setRequestProperty("Range", str3);
        }
        return httpURLConnection;
    }

    static class Resp {
        byte[] body;
        int code;
        String ctype;

        Resp() {
        }
    }

    Resp fetch(String str, String str2, String str3, int i) throws IOException {
        IOException e = null;
        int i2 = 0;
        while (i2 < 3) {
            try {
                HttpURLConnection httpURLConnectionOpen = open(str, str2, str3, i);
                int responseCode = httpURLConnectionOpen.getResponseCode();
                InputStream errorStream = responseCode >= 400 ? httpURLConnectionOpen.getErrorStream() : httpURLConnectionOpen.getInputStream();
                byte[] all = errorStream == null ? new byte[0] : readAll(errorStream);
                Resp resp = new Resp();
                resp.code = responseCode;
                resp.ctype = httpURLConnectionOpen.getContentType();
                resp.body = all;
                if (responseCode < 400) {
                    return resp;
                }
                e = new IOException("HTTP " + responseCode);
                i2++;
                try {
                    Thread.sleep(((long) i2) * 350);
                } catch (InterruptedException unused) {
                    Thread.currentThread().interrupt();
                }
            } catch (IOException e2) {
                e = e2;
            }
        }
        if (e == null) {
            throw new IOException("网络请求失败");
        }
        throw e;
    }

    static byte[] readAll(InputStream inputStream) throws IOException {
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[32768];
            while (true) {
                int i = inputStream.read(bArr);
                if (i <= 0) {
                    break;
                }
                byteArrayOutputStream.write(bArr, 0, i);
            }
            byte[] byteArray = byteArrayOutputStream.toByteArray();
            if (inputStream != null) {
                inputStream.close();
            }
            return byteArray;
        } catch (Throwable th) {
            if (inputStream != null) {
                try {
                    inputStream.close();
                } catch (Throwable th2) {
                    th.addSuppressed(th2);
                }
            }
            throw th;
        }
    }

    JSONObject getJson(String str) throws Exception {
        return new JSONObject(new String(fetch(str, HOME, null, 20).body, StandardCharsets.UTF_8));
    }

    void bootstrap() {
        if (this.booted) {
            return;
        }
        this.booted = true;
        try {
            fetch(HOME, HOME, null, 12);
        } catch (Exception unused) {
        }
    }

    private String[] wbiKeys() {
        Object objCacheGet = cacheGet("wbi");
        if (objCacheGet != null) {
            return (String[]) objCacheGet;
        }
        try {
            JSONObject jSONObject = getJson("https://api.bilibili.com/x/web-interface/nav").getJSONObject("data").getJSONObject("wbi_img");
            String string = jSONObject.getString("img_url");
            String string2 = jSONObject.getString("sub_url");
            String[] strArr = {string.substring(string.lastIndexOf(47) + 1).split("\\.")[0], string2.substring(string2.lastIndexOf(47) + 1).split("\\.")[0]};
            cachePut("wbi", strArr, 1800000L);
            return strArr;
        } catch (Exception unused) {
            return new String[]{"", ""};
        }
    }

    private static String mixin(String str, String str2) {
        String str3 = str + str2;
        StringBuilder sb = new StringBuilder();
        for (int i : MIXIN_TAB) {
            if (i < str3.length()) {
                sb.append(str3.charAt(i));
            }
        }
        return sb.length() > 32 ? sb.substring(0, 32) : sb.toString();
    }

    static String md5(String str) {
        try {
            byte[] bArrDigest = MessageDigest.getInstance("MD5").digest(str.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bArrDigest) {
                sb.append(String.format("%02x", Integer.valueOf(b & 255)));
            }
            return sb.toString();
        } catch (Exception unused) {
            return "";
        }
    }

    static String enc(String str) {
        try {
            return URLEncoder.encode(str, "UTF-8");
        } catch (Exception unused) {
            return str;
        }
    }

    private String wbiSign(TreeMap<String, String> treeMap) {
        String[] strArrWbiKeys = wbiKeys();
        TreeMap<String, String> treeMap2 = new TreeMap<>(treeMap);
        treeMap2.put("wts", String.valueOf(System.currentTimeMillis() / 1000));
        TreeMap<String, String> treeMap3 = new TreeMap<>();
        for (Map.Entry<String, String> entry : treeMap2.entrySet()) {
            treeMap3.put(entry.getKey(), entry.getValue().replaceAll("[!'()*]", ""));
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry2 : treeMap3.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(entry2.getKey());
            sb.append('=');
            sb.append(enc(entry2.getValue()));
        }
        treeMap3.put("w_rid", md5(sb + mixin(strArrWbiKeys[0], strArrWbiKeys[1])));
        StringBuilder sb2 = new StringBuilder();
        for (Map.Entry<String, String> entry3 : treeMap3.entrySet()) {
            if (sb2.length() > 0) {
                sb2.append('&');
            }
            sb2.append(entry3.getKey());
            sb2.append('=');
            sb2.append(enc(entry3.getValue()));
        }
        return sb2.toString();
    }

    JSONObject api(String str, TreeMap<String, String> treeMap, boolean z) throws Exception {
        String str2;
        String strWbiSign = z ? wbiSign(treeMap) : query(treeMap);
        StringBuilder sb = new StringBuilder(API);
        sb.append(str);
        if (strWbiSign.isEmpty()) {
            str2 = "";
        } else {
            str2 = "?" + strWbiSign;
        }
        sb.append(str2);
        JSONObject json = getJson(sb.toString());
        if (json.optInt("code", -1) == 0) {
            return json;
        }
        throw new ApiException(str + " code=" + json.optInt("code") + " " + json.optString("message"));
    }

    static String query(TreeMap<String, String> treeMap) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : treeMap.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(entry.getKey());
            sb.append('=');
            sb.append(enc(entry.getValue()));
        }
        return sb.toString();
    }

    static TreeMap<String, String> params(Object... objArr) {
        TreeMap<String, String> treeMap = new TreeMap<>();
        int i = 0;
        while (true) {
            int i2 = i + 1;
            if (i2 >= objArr.length) {
                return treeMap;
            }
            treeMap.put(String.valueOf(objArr[i]), String.valueOf(objArr[i2]));
            i += 2;
        }
    }

    static String countCn(long j) {
        if (j >= 100000000) {
            return String.format(Locale.US, "%.1f亿", Double.valueOf(j / 1.0E8d)).replace(".0亿", "亿");
        }
        if (j >= 10000) {
            return String.format(Locale.US, "%.1f万", Double.valueOf(j / 10000.0d)).replace(".0万", "万");
        }
        return String.valueOf(j);
    }

    static String durCn(long j) {
        long j2 = j / 3600;
        long j3 = (j % 3600) / 60;
        long j4 = j % 60;
        if (j2 > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", Long.valueOf(j2), Long.valueOf(j3), Long.valueOf(j4));
        }
        return String.format(Locale.US, "%02d:%02d", Long.valueOf(j3), Long.valueOf(j4));
    }

    static String durStr(Object obj) {
        if (obj == null) {
            return "";
        }
        if (obj instanceof Number) {
            return durCn(((Number) obj).longValue());
        }
        String strTrim = obj.toString().trim();
        if (strTrim.isEmpty() || "null".equals(strTrim)) {
            return "";
        }
        if (strTrim.indexOf(58) < 0) {
            try {
                return durCn(Long.parseLong(strTrim));
            } catch (NumberFormatException unused) {
                return strTrim;
            }
        }
        String[] strArrSplit = strTrim.split(":");
        try {
            if (strArrSplit.length == 2) {
                return Integer.parseInt(strArrSplit[0].trim()) + ":" + String.format(Locale.US, "%02d", Integer.valueOf(Integer.parseInt(strArrSplit[1].trim())));
            }
            if (strArrSplit.length != 3) {
                return strTrim;
            }
            return Integer.parseInt(strArrSplit[0].trim()) + ":" + String.format(Locale.US, "%02d:%02d", Integer.valueOf(Integer.parseInt(strArrSplit[1].trim())), Integer.valueOf(Integer.parseInt(strArrSplit[2].trim())));
        } catch (NumberFormatException unused2) {
            return strTrim;
        }
    }

    static String https(String str) {
        if (str == null) {
            return "";
        }
        if (str.startsWith("//")) {
            return "https:" + str;
        }
        if (str.startsWith("http://")) {
            return "https://" + str.substring(7);
        }
        return str;
    }

    static String pic(String str) {
        if (str == null || str.isEmpty() || "null".equals(str)) {
            return "";
        }
        return "/api/img?u=" + enc(https(str));
    }

    static String proxyStream(String str) {
        return "/api/stream?u=" + enc(https(str));
    }

    static String relTime(long j) {
        long jMax = Math.max(0L, (System.currentTimeMillis() / 1000) - j);
        if (jMax < 60) {
            return "刚刚";
        }
        if (jMax < 3600) {
            return (jMax / 60) + "分钟前";
        }
        if (jMax < 86400) {
            return (jMax / 3600) + "小时前";
        }
        if (jMax < 2592000) {
            return (jMax / 86400) + "天前";
        }
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(j * 1000));
    }

    static String stripTags(String str) {
        return str == null ? "" : str.replaceAll("<[^>]+>", "").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'");
    }

    JSONObject home(int i, int i3, boolean z) throws Exception {
        String str = "home:" + i + ":" + i3;
        Object objCacheGet = z ? null : cacheGet(str);
        if (objCacheGet != null) {
            return (JSONObject) objCacheGet;
        }
        String str2 = "https://api.bilibili.com/x/web-interface/wbi/index/top/feed/rcmd?ps=" + i + "&fresh_type=3&feed_version=V8&web_location=1430650";
        if (z) {
            int iRandom = ((int) (Math.random() * 999.0d)) + 1;
            str2 = str2 + "&fresh_idx=" + iRandom + "&fresh_idx_1h=" + iRandom;
        } else if (i3 > 0) {
            str2 = str2 + "&fresh_idx=" + i3 + "&fresh_idx_1h=" + i3;
        }
        JSONObject json = getJson(str2);
        if (json.optInt("code", -1) != 0) {
            throw new ApiException("rcmd code=" + json.optInt("code"));
        }
        JSONArray jSONArrayOptJSONArray = json.getJSONObject("data").optJSONArray("item");
        JSONArray jSONArray = new JSONArray();
        if (jSONArrayOptJSONArray != null) {
            for (int i2 = 0; i2 < jSONArrayOptJSONArray.length(); i2++) {
                JSONObject jSONObjectOptJSONObject = jSONArrayOptJSONArray.optJSONObject(i2);
                if (jSONObjectOptJSONObject != null && "av".equals(jSONObjectOptJSONObject.optString("goto")) && !jSONObjectOptJSONObject.optString("bvid").isEmpty()) {
                    JSONObject jSONObjectOptJSONObject2 = jSONObjectOptJSONObject.optJSONObject("owner");
                    if (jSONObjectOptJSONObject2 == null) {
                        jSONObjectOptJSONObject2 = new JSONObject();
                    }
                    JSONObject jSONObjectOptJSONObject3 = jSONObjectOptJSONObject.optJSONObject("stat");
                    if (jSONObjectOptJSONObject3 == null) {
                        jSONObjectOptJSONObject3 = new JSONObject();
                    }
                    jSONArray.put(new JSONObject().put("bvid", jSONObjectOptJSONObject.optString("bvid")).put("cid", jSONObjectOptJSONObject.optLong("cid")).put("title", stripTags(jSONObjectOptJSONObject.optString("title"))).put("cover", pic(jSONObjectOptJSONObject.optString("pic"))).put("dur", durStr(jSONObjectOptJSONObject.opt("duration"))).put("up", jSONObjectOptJSONObject2.optString("name")).put("face", pic(jSONObjectOptJSONObject2.optString("face"))).put("views", countCn(jSONObjectOptJSONObject3.optLong("view"))).put("danmaku", countCn(jSONObjectOptJSONObject3.optLong("danmaku"))).put("likes", jSONObjectOptJSONObject3.optLong("like")).put("pubdate", jSONObjectOptJSONObject.optLong("pubdate")));
                }
            }
        }
        JSONObject jSONObjectPut = new JSONObject().put("items", jSONArray).put("nextIdx", i3 + i);
        cachePut(str, jSONObjectPut, 120000L);
        return jSONObjectPut;
    }

    JSONObject rank(String str) throws Exception {
        String str2 = "rank:" + str;
        Object objCacheGet = cacheGet(str2);
        if (objCacheGet != null) {
            return (JSONObject) objCacheGet;
        }
        JSONObject json = getJson("https://api.bilibili.com/x/web-interface/ranking/v2?rid=" + str + "&type=all&web_location=333.934");
        if (json.optInt("code", -1) != 0) {
            throw new ApiException("rank code=" + json.optInt("code"));
        }
        JSONArray jSONArrayOptJSONArray = json.getJSONObject("data").optJSONArray("list");
        JSONArray jSONArray = new JSONArray();
        // 排行榜接口无分页，一次返回全榜（约 100 条）；放宽上限而不是假装分页
        for (int i = 0; jSONArrayOptJSONArray != null && i < jSONArrayOptJSONArray.length() && i < 100; i++) {
            JSONObject jSONObjectOptJSONObject = jSONArrayOptJSONArray.optJSONObject(i);
            if (jSONObjectOptJSONObject != null) {
                JSONObject jSONObjectOptJSONObject2 = jSONObjectOptJSONObject.optJSONObject("stat");
                if (jSONObjectOptJSONObject2 == null) {
                    jSONObjectOptJSONObject2 = new JSONObject();
                }
                JSONObject jSONObjectOptJSONObject3 = jSONObjectOptJSONObject.optJSONObject("owner");
                if (jSONObjectOptJSONObject3 == null) {
                    jSONObjectOptJSONObject3 = new JSONObject();
                }
                jSONArray.put(new JSONObject().put("bvid", jSONObjectOptJSONObject.optString("bvid")).put("cid", jSONObjectOptJSONObject.optLong("cid")).put("title", stripTags(jSONObjectOptJSONObject.optString("title"))).put("cover", pic(jSONObjectOptJSONObject.optString("pic"))).put("dur", durStr(jSONObjectOptJSONObject.opt("duration"))).put("up", jSONObjectOptJSONObject3.optString("name")).put("face", pic(jSONObjectOptJSONObject3.optString("face"))).put("views", countCn(jSONObjectOptJSONObject2.optLong("view"))).put("danmaku", countCn(jSONObjectOptJSONObject2.optLong("danmaku"))).put("likes", jSONObjectOptJSONObject2.optLong("like")).put("pubdate", jSONObjectOptJSONObject.optLong("pubdate")));
            }
        }
        JSONObject jSONObjectPut = new JSONObject().put("items", jSONArray);
        cachePut(str2, jSONObjectPut, 300000L);
        return jSONObjectPut;
    }

    private static boolean noResults(JSONObject jSONObject) {
        JSONObject jSONObjectOptJSONObject;
        return jSONObject == null || jSONObject.optInt("code", -1) != 0 || (jSONObjectOptJSONObject = jSONObject.optJSONObject("data")) == null || jSONObjectOptJSONObject.optJSONArray("result") == null || jSONObjectOptJSONObject.optJSONArray("result").length() == 0;
    }

    JSONObject search(String str, int i) throws Exception {
        JSONObject json;
        if (str == null || str.trim().isEmpty()) {
            return new JSONObject().put("items", new JSONArray()).put("numPages", 0);
        }
        String str2 = "search:" + str + ":" + i;
        Object objCacheGet = cacheGet(str2);
        if (objCacheGet != null) {
            return (JSONObject) objCacheGet;
        }
        TreeMap<String, String> treeMapParams = params("search_type", "video", "keyword", str, "page", Integer.valueOf(i), "page_size", 20, "order", "totalrank", "web_location", "1430650");
        try {
            json = getJson("https://api.bilibili.com/x/web-interface/wbi/search/type?" + wbiSign(treeMapParams));
        } catch (Exception unused) {
            json = null;
        }
        if (noResults(json)) {
            try {
                JSONObject json2 = getJson("https://api.bilibili.com/x/web-interface/search/type?" + query(treeMapParams));
                if (!noResults(json2) || json == null || json.optInt("code", -1) != 0) {
                    json = json2;
                }
            } catch (Exception e) {
                if (json == null) {
                    throw e;
                }
            }
        }
        if (noResults(json)) {
            try {
                Thread.sleep(300L);
                JSONObject json3 = getJson("https://api.bilibili.com/x/web-interface/wbi/search/type?" + wbiSign(treeMapParams));
                if (!noResults(json3)) {
                    json = json3;
                }
            } catch (Exception unused2) {
            }
        }
        if (json.optInt("code", -1) != 0) {
            throw new ApiException("search code=" + json.optInt("code"));
        }
        JSONObject jSONObjectOptJSONObject = json.optJSONObject("data");
        JSONArray jSONArrayOptJSONArray = jSONObjectOptJSONObject != null ? jSONObjectOptJSONObject.optJSONArray("result") : null;
        JSONArray jSONArray = new JSONArray();
        for (int i2 = 0; jSONArrayOptJSONArray != null && i2 < jSONArrayOptJSONArray.length(); i2++) {
            JSONObject jSONObjectOptJSONObject2 = jSONArrayOptJSONArray.optJSONObject(i2);
            if (jSONObjectOptJSONObject2 != null) {
                jSONArray.put(new JSONObject().put("bvid", jSONObjectOptJSONObject2.optString("bvid")).put("title", stripTags(jSONObjectOptJSONObject2.optString("title"))).put("cover", pic(jSONObjectOptJSONObject2.optString("pic"))).put("dur", durStr(jSONObjectOptJSONObject2.opt("duration"))).put("up", jSONObjectOptJSONObject2.optString("author")).put("views", countCn(jSONObjectOptJSONObject2.optLong("play"))).put("danmaku", countCn(jSONObjectOptJSONObject2.optLong("video_review"))).put("date", jSONObjectOptJSONObject2.optLong("pubdate")));
            }
        }
        JSONObject jSONObjectPut = new JSONObject().put("items", jSONArray).put("numPages", jSONObjectOptJSONObject != null ? jSONObjectOptJSONObject.optInt("numPages", 1) : 1).put("numResults", jSONObjectOptJSONObject == null ? jSONArray.length() : jSONObjectOptJSONObject.optLong("numResults", jSONArray.length()));
        if (jSONArray.length() > 0) {
            cachePut(str2, jSONObjectPut, 120000L);
        }
        return jSONObjectPut;
    }

    JSONObject view(String str) throws Exception {
        int i = 0;
        JSONObject jSONObject = api("/x/web-interface/view", params("bvid", str), false).getJSONObject("data");
        JSONArray jSONArray = new JSONArray();
        String str2 = "pages";
        JSONArray jSONArrayOptJSONArray = jSONObject.optJSONArray("pages");
        for (int i2 = 0; jSONArrayOptJSONArray != null && i2 < jSONArrayOptJSONArray.length(); i2++) {
            JSONObject jSONObjectOptJSONObject = jSONArrayOptJSONArray.optJSONObject(i2);
            if (jSONObjectOptJSONObject != null) {
                jSONArray.put(new JSONObject().put("cid", jSONObjectOptJSONObject.optLong("cid")).put("page", jSONObjectOptJSONObject.optInt("page")).put("part", jSONObjectOptJSONObject.optString("part")).put("duration", jSONObjectOptJSONObject.optLong("duration")));
            }
        }
        JSONObject jSONObjectOptJSONObject2 = jSONObject.optJSONObject("owner");
        if (jSONObjectOptJSONObject2 == null) {
            jSONObjectOptJSONObject2 = new JSONObject();
        }
        JSONObject jSONObjectOptJSONObject3 = jSONObject.optJSONObject("stat");
        if (jSONObjectOptJSONObject3 == null) {
            jSONObjectOptJSONObject3 = new JSONObject();
        }
        JSONObject jSONObject2 = new JSONObject();
        String[] strArr = {"view", "danmaku", "reply", "like", "coin", "favorite", "share"};
        while (i < 7) {
            String str3 = strArr[i];
            jSONObject2.put(str3, jSONObjectOptJSONObject3.optLong(str3));
            i++;
            str2 = str2;
        }
        return new JSONObject().put("bvid", jSONObject.optString("bvid")).put("aid", jSONObject.optLong("aid")).put("cid", jSONObject.optLong("cid")).put("title", jSONObject.optString("title")).put("cover", pic(jSONObject.optString("pic"))).put("desc", jSONObject.optString("desc")).put("duration", jSONObject.optLong("duration")).put("pubdate", jSONObject.optLong("pubdate")).put("owner", new JSONObject().put("name", jSONObjectOptJSONObject2.optString("name")).put("mid", jSONObjectOptJSONObject2.optLong("mid")).put("face", pic(jSONObjectOptJSONObject2.optString("face")))).put("stat", jSONObject2).put(str2, jSONArray);
    }

    JSONObject playurl(String str, String str2, String str3) throws Exception {
        // 允许客户端指定清晰度；缺省或非法值回退到登录态默认档（登录 1080P / 游客 720P）
        int qn = hasLogin() ? 80 : 64;
        if (str3 != null && !str3.isEmpty()) {
            try {
                int parsed = Integer.parseInt(str3);
                if (parsed > 0) qn = parsed;
            } catch (Exception unused) {
            }
        }
        JSONObject json = getJson("https://api.bilibili.com/x/player/playurl?bvid=" + enc(str) + "&cid=" + enc(str2) + "&qn=" + qn + "&fnval=0&fnver=0&fourk=1");
        JSONObject jSONObjectOptJSONObject = json.optJSONObject("data");
        JSONArray jSONArrayOptJSONArray = jSONObjectOptJSONObject == null ? null : jSONObjectOptJSONObject.optJSONArray("durl");
        if (json.optInt("code", -1) != 0 || jSONArrayOptJSONArray == null || jSONArrayOptJSONArray.length() == 0) {
            throw new ApiException("playurl code=" + json.optInt("code"));
        }
        JSONObject jSONObject = jSONArrayOptJSONArray.getJSONObject(0);
        JSONArray jSONArrayOptJSONArray2 = jSONObjectOptJSONObject.optJSONArray("accept_description");
        JSONObject jSONObjectPut = new JSONObject().put("quality", jSONObjectOptJSONObject.optInt("quality"));
        if (jSONArrayOptJSONArray2 == null) {
            jSONArrayOptJSONArray2 = new JSONArray();
        }
        JSONArray jSONArrayAcceptQn = jSONObjectOptJSONObject.optJSONArray("accept_quality");
        if (jSONArrayAcceptQn == null) {
            jSONArrayAcceptQn = new JSONArray();
        }
        // 保留上游已签名的备用线路，供播放页在主线路失败/超时时按序切换（不伪造 CDN 路由）
        JSONArray backups = new JSONArray();
        JSONArray backupUrls = jSONObject.optJSONArray("backup_url");
        if (backupUrls != null) {
            for (int i = 0; i < backupUrls.length(); i++) {
                String backup = backupUrls.optString(i, "");
                if (!backup.isEmpty()) {
                    backups.put(proxyStream(backup));
                }
            }
        }
        return jSONObjectPut.put("accept", jSONArrayOptJSONArray2).put("acceptQn", jSONArrayAcceptQn).put("url", proxyStream(jSONObject.optString("url"))).put("backups", backups).put("size", jSONObject.optLong("size")).put("length", jSONObject.optLong("length")).put("login", hasLogin());
    }

    JSONObject related(String str) throws Exception {
        JSONArray jSONArrayOptJSONArray = api("/x/web-interface/archive/related", params("bvid", str), false).optJSONArray("data");
        JSONArray jSONArray = new JSONArray();
        for (int i = 0; jSONArrayOptJSONArray != null && i < jSONArrayOptJSONArray.length() && i < 20; i++) {
            JSONObject jSONObjectOptJSONObject = jSONArrayOptJSONArray.optJSONObject(i);
            if (jSONObjectOptJSONObject != null) {
                JSONObject jSONObjectOptJSONObject2 = jSONObjectOptJSONObject.optJSONObject("owner");
                if (jSONObjectOptJSONObject2 == null) {
                    jSONObjectOptJSONObject2 = new JSONObject();
                }
                JSONObject jSONObjectOptJSONObject3 = jSONObjectOptJSONObject.optJSONObject("stat");
                if (jSONObjectOptJSONObject3 == null) {
                    jSONObjectOptJSONObject3 = new JSONObject();
                }
                jSONArray.put(new JSONObject().put("bvid", jSONObjectOptJSONObject.optString("bvid")).put("title", stripTags(jSONObjectOptJSONObject.optString("title"))).put("cover", pic(jSONObjectOptJSONObject.optString("pic"))).put("dur", durStr(jSONObjectOptJSONObject.opt("duration"))).put("up", jSONObjectOptJSONObject2.optString("name")).put("views", countCn(jSONObjectOptJSONObject3.optLong("view"))).put("danmaku", countCn(jSONObjectOptJSONObject3.optLong("danmaku"))).put("date", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(jSONObjectOptJSONObject.optLong("pubdate") * 1000))));
            }
        }
        return new JSONObject().put("items", jSONArray);
    }

    JSONObject replies(String str, int i, String str2) throws Exception {
        long j = view(str).getLong("aid");
        String str3 = str2 == null ? "" : str2;
        if (hasLogin()) {
            Object[] objArr = new Object[12];
            objArr[0] = "oid";
            objArr[1] = Long.valueOf(j);
            objArr[2] = "type";
            objArr[3] = 1;
            objArr[4] = "mode";
            objArr[5] = Integer.valueOf(i == 2 ? 3 : 2);
            objArr[6] = "plat";
            objArr[7] = 1;
            objArr[8] = "web_location";
            objArr[9] = 1315875;
            objArr[10] = "pagination_str";
            objArr[11] = "{\"offset\":\"" + str3 + "\"}";
            JSONObject json = getJson("https://api.bilibili.com/x/v2/reply/wbi/main?" + wbiSign(params(objArr)));
            if (json.optInt("code", -1) == 0) {
                JSONObject jSONObjectOptJSONObject = json.optJSONObject("data");
                if (jSONObjectOptJSONObject == null) {
                    jSONObjectOptJSONObject = new JSONObject();
                }
                JSONObject jSONObjectOptJSONObject2 = jSONObjectOptJSONObject.optJSONObject("cursor");
                if (jSONObjectOptJSONObject2 == null) {
                    jSONObjectOptJSONObject2 = new JSONObject();
                }
                JSONObject jSONObjectOptJSONObject3 = jSONObjectOptJSONObject2.optJSONObject("pagination_reply");
                String strOptString = jSONObjectOptJSONObject3 != null ? jSONObjectOptJSONObject3.optString("next_offset", "") : "";
                return new JSONObject().put("items", replyItems(jSONObjectOptJSONObject.optJSONArray("replies"))).put("total", jSONObjectOptJSONObject2.optLong("all_count")).put("next", strOptString).put("isEnd", jSONObjectOptJSONObject2.optBoolean("is_end") || strOptString.isEmpty()).put("limited", false);
            }
        }
        JSONObject json2 = getJson("https://api.bilibili.com/x/v2/reply?" + query(params("type", 1, "oid", Long.valueOf(j), "sort", Integer.valueOf(i), "ps", 20, "pn", 1, "nohot", 0)));
        int iOptInt = json2.optInt("code", -1);
        if (iOptInt != 0) {
            throw new ApiException("reply code=" + iOptInt);
        }
        JSONObject jSONObjectOptJSONObject4 = json2.optJSONObject("data");
        if (jSONObjectOptJSONObject4 == null) {
            jSONObjectOptJSONObject4 = new JSONObject();
        }
        JSONObject jSONObjectOptJSONObject5 = jSONObjectOptJSONObject4.optJSONObject("page");
        return new JSONObject().put("items", replyItems(jSONObjectOptJSONObject4.optJSONArray("replies"))).put("total", jSONObjectOptJSONObject5 == null ? 0L : jSONObjectOptJSONObject5.optLong("count")).put("next", "").put("isEnd", true).put("limited", true ^ hasLogin());
    }

    JSONObject replySub(String str, String str2, int i) throws Exception {
        long j = view(str).getLong("aid");
        StringBuilder sb = new StringBuilder("https://api.bilibili.com/x/v2/reply/reply?");
        boolean z = true;
        sb.append(query(params("type", 1, "oid", Long.valueOf(j), "root", str2, "ps", 20, "pn", Integer.valueOf(Math.max(1, i)), "nohot", 0)));
        JSONObject json = getJson(sb.toString());
        int iOptInt = json.optInt("code", -1);
        if (iOptInt != 0) {
            throw new ApiException("reply/reply code=" + iOptInt);
        }
        JSONObject jSONObjectOptJSONObject = json.optJSONObject("data");
        if (jSONObjectOptJSONObject == null) {
            jSONObjectOptJSONObject = new JSONObject();
        }
        JSONObject jSONObjectOptJSONObject2 = jSONObjectOptJSONObject.optJSONObject("page");
        int iOptInt2 = jSONObjectOptJSONObject2 != null ? jSONObjectOptJSONObject2.optInt("size", 20) : 20;
        int iMax = jSONObjectOptJSONObject2 == null ? Math.max(1, i) : jSONObjectOptJSONObject2.optInt("num", Math.max(1, i));
        long jOptLong = jSONObjectOptJSONObject2 == null ? 0L : jSONObjectOptJSONObject2.optLong("count");
        JSONArray jSONArrayReplyItems = replyItems(jSONObjectOptJSONObject.optJSONArray("replies"));
        boolean z2 = i > 1 && jSONArrayReplyItems.length() == 0 && !hasLogin();
        JSONObject jSONObjectPut = new JSONObject().put("items", jSONArrayReplyItems).put("total", jOptLong).put("page", iMax).put("limited", z2);
        if (!z2 && ((long) iMax) * ((long) iOptInt2) < jOptLong) {
            z = false;
        }
        return jSONObjectPut.put("isEnd", z);
    }

    private static String htmlText(String str) {
        if (str == null || str.isEmpty() || str.indexOf(38) < 0) {
            return str == null ? "" : str;
        }
        Matcher matcher = Pattern.compile("&#(\\d+);").matcher(str.replace("&quot;", "\"").replace("&#34;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ").replace("&amp;", "&"));
        StringBuffer stringBuffer = new StringBuffer();
        while (matcher.find()) {
            try {
                matcher.appendReplacement(stringBuffer, String.valueOf((char) Integer.parseInt(matcher.group(1))));
            } catch (Exception unused) {
                matcher.appendReplacement(stringBuffer, matcher.group());
            }
        }
        matcher.appendTail(stringBuffer);
        return stringBuffer.toString();
    }

    private JSONArray replyItems(JSONArray jSONArray) throws Exception {
        int i;
        JSONArray jSONArray2;
        String str;
        JSONObject jSONObject;
        JSONObject jSONObject2;
        JSONObject jSONObject3;
        JSONArray jSONArray3 = new JSONArray();
        int i2 = 0;
        while (jSONArray != null && i2 < jSONArray.length()) {
            JSONObject jSONObjectOptJSONObject = jSONArray.optJSONObject(i2);
            if (jSONObjectOptJSONObject == null) {
                i = i2;
            } else {
                String str2 = "member";
                JSONObject jSONObjectOptJSONObject2 = jSONObjectOptJSONObject.optJSONObject("member");
                if (jSONObjectOptJSONObject2 == null) {
                    jSONObjectOptJSONObject2 = new JSONObject();
                }
                String str3 = "content";
                JSONObject jSONObjectOptJSONObject3 = jSONObjectOptJSONObject.optJSONObject("content");
                JSONArray jSONArray4 = new JSONArray();
                String str4 = "replies";
                JSONArray jSONArrayOptJSONArray = jSONObjectOptJSONObject.optJSONArray("replies");
                int i3 = 0;
                while (true) {
                    i = i2;
                    jSONArray2 = jSONArray3;
                    str = str4;
                    jSONObject = jSONObjectOptJSONObject3;
                    jSONObject2 = jSONObjectOptJSONObject2;
                    jSONObject3 = jSONObjectOptJSONObject;
                    if (jSONArrayOptJSONArray == null || i3 >= jSONArrayOptJSONArray.length() || i3 >= 3) {
                        break;
                    }
                    JSONObject jSONObjectOptJSONObject4 = jSONArrayOptJSONArray.optJSONObject(i3);
                    if (jSONObjectOptJSONObject4 != null) {
                        JSONObject jSONObjectOptJSONObject5 = jSONObjectOptJSONObject4.optJSONObject(str2);
                        if (jSONObjectOptJSONObject5 == null) {
                            jSONObjectOptJSONObject5 = new JSONObject();
                        }
                        JSONObject jSONObject4 = jSONObjectOptJSONObject5;
                        JSONObject jSONObjectOptJSONObject6 = jSONObjectOptJSONObject4.optJSONObject(str3);
                        jSONArray4.put(new JSONObject().put("name", htmlText(jSONObject4.optString("uname"))).put("face", pic(jSONObject4.optString("avatar"))).put("text", jSONObjectOptJSONObject6 != null ? htmlText(jSONObjectOptJSONObject6.optString("message")) : "").put("time", relTime(jSONObjectOptJSONObject4.optLong("ctime"))).put("likes", jSONObjectOptJSONObject4.optLong("like")));
                    }
                    i3++;
                    i2 = i;
                    jSONArray3 = jSONArray2;
                    str4 = str;
                    jSONObjectOptJSONObject3 = jSONObject;
                    jSONObjectOptJSONObject2 = jSONObject2;
                    jSONObjectOptJSONObject = jSONObject3;
                    jSONArrayOptJSONArray = jSONArrayOptJSONArray;
                    str2 = str2;
                    str3 = str3;
                }
                jSONArray3 = jSONArray2;
                jSONArray3.put(new JSONObject().put("id", String.valueOf(jSONObject3.optLong("rpid"))).put("name", htmlText(jSONObject2.optString("uname"))).put("face", pic(jSONObject2.optString("avatar"))).put("text", jSONObject != null ? htmlText(jSONObject.optString("message")) : "").put("time", relTime(jSONObject3.optLong("ctime"))).put("likes", jSONObject3.optLong("like")).put(str, jSONArray4).put("rcount", jSONObject3.optLong("rcount")));
            }
            i2 = i + 1;
        }
        return jSONArray3;
    }

    JSONObject danmaku(String str) throws Exception {
        String str2;
        String str3 = "dm:" + str;
        Object objCacheGet = cacheGet(str3);
        if (objCacheGet != null) {
            return (JSONObject) objCacheGet;
        }
        byte[] bArrInflate = null;
        byte[] bArr = fetch("https://api.bilibili.com/x/v1/dm/list.so?oid=" + enc(str), HOME, null, 20).body;
        if (bArr.length > 0 && bArr[0] != 60) {
            try {
                bArrInflate = inflate(bArr, true);
            } catch (Exception unused) {
            }
            if (bArrInflate == null) {
                try {
                    bArrInflate = inflate(bArr, false);
                } catch (Exception unused2) {
                }
            }
            if (bArrInflate != null) {
                bArr = bArrInflate;
            }
            str2 = new String(bArr, StandardCharsets.UTF_8);
        } else {
            str2 = new String(bArr, StandardCharsets.UTF_8);
        }
        Matcher matcher = Pattern.compile("<d p=\"([^\"]+)\"[^>]*>([^<]*)</d>").matcher(str2);
        ArrayList arrayList = new ArrayList();
        while (matcher.find()) {
            String[] strArrSplit = matcher.group(1).split(",");
            try {
                arrayList.add(new JSONObject().put("time", Double.parseDouble(strArrSplit[0])).put("mode", Integer.parseInt(strArrSplit[1])).put("color", Integer.parseInt(strArrSplit[3])).put("text", matcher.group(2)));
            } catch (Exception unused3) {
            }
        }
        Collections.sort(arrayList, Comparator.comparingDouble(new ToDoubleFunction() { // from class: com.pilil.app.Bili$$ExternalSyntheticLambda0
            @Override // java.util.function.ToDoubleFunction
            public final double applyAsDouble(Object obj) {
                return ((JSONObject) obj).optDouble("time");
            }
        }));
        JSONArray jSONArray = new JSONArray();
        for (int i = 0; i < arrayList.size() && i < 2000; i++) {
            jSONArray.put(arrayList.get(i));
        }
        JSONObject jSONObjectPut = new JSONObject().put("items", jSONArray);
        cachePut(str3, jSONObjectPut, 600000L);
        return jSONObjectPut;
    }

    private static byte[] inflate(byte[] bArr, boolean z) throws Exception {
        int iInflate;
        Inflater inflater = new Inflater(z);
        inflater.setInput(bArr);
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        byte[] bArr2 = new byte[32768];
        while (!inflater.finished() && ((iInflate = inflater.inflate(bArr2)) != 0 || (!inflater.needsInput() && !inflater.needsDictionary()))) {
            byteArrayOutputStream.write(bArr2, 0, iInflate);
        }
        inflater.end();
        if (byteArrayOutputStream.size() == 0) {
            throw new IOException("empty");
        }
        return byteArrayOutputStream.toByteArray();
    }

    Raw image(String str) throws Exception {
        if (!allowed(hostOf(str), IMG_HOSTS)) {
            throw new ApiException("图片来源不在允许列表");
        }
        String str2 = "img:" + md5(str);
        Object objCacheGet = cacheGet(str2);
        if (objCacheGet != null) {
            return (Raw) objCacheGet;
        }
        Resp respFetch = fetch(str, HOME, null, 25);
        Raw raw = new Raw(respFetch.body, respFetch.ctype == null ? "image/jpeg" : respFetch.ctype);
        cachePut(str2, raw, 86400000L);
        return raw;
    }

    JSONObject me() throws Exception {
        String strCountCn;
        Object objCountCn = null;
        JSONObject jSONObjectOptJSONObject;
        JSONObject jSONObjectOptJSONObject2 = getJson("https://api.bilibili.com/x/web-interface/nav").optJSONObject("data");
        if (jSONObjectOptJSONObject2 == null || !jSONObjectOptJSONObject2.optBoolean("isLogin")) {
            return new JSONObject().put("login", false);
        }
        long jOptLong = jSONObjectOptJSONObject2.optLong("mid");
        JSONObject jSONObjectOptJSONObject3 = jSONObjectOptJSONObject2.optJSONObject("level_info");
        Object obj = null;
        try {
            JSONObject json = getJson("https://api.bilibili.com/x/relation/stat?vmid=" + jOptLong);
            if (json.optInt("code") != 0 || (jSONObjectOptJSONObject = json.optJSONObject("data")) == null) {
                objCountCn = null;
            } else {
                strCountCn = countCn(jSONObjectOptJSONObject.optLong("follower"));
                try {
                    objCountCn = countCn(jSONObjectOptJSONObject.optLong("following"));
                } catch (Exception unused) {
                    objCountCn = null;
                }
                obj = strCountCn;
            }
        } catch (Exception unused2) {
            strCountCn = null;
        }
        JSONObject jSONObjectPut = new JSONObject().put("login", true).put("mid", jOptLong).put("uname", jSONObjectOptJSONObject2.optString("uname")).put("face", pic(jSONObjectOptJSONObject2.optString("face"))).put("level", jSONObjectOptJSONObject3 == null ? 0 : jSONObjectOptJSONObject3.optInt("current_level")).put("coins", jSONObjectOptJSONObject2.optLong("money"));
        if (obj == null) {
            obj = JSONObject.NULL;
        }
        JSONObject jSONObjectPut2 = jSONObjectPut.put("fans", obj);
        if (objCountCn == null) {
            objCountCn = JSONObject.NULL;
        }
        return jSONObjectPut2.put("following", objCountCn).put("vip", jSONObjectOptJSONObject2.optInt("vipStatus") != 0);
    }

    JSONObject upstat(String str) throws Exception {
        if (str == null || str.isEmpty()) {
            return new JSONObject().put("likes", JSONObject.NULL);
        }
        JSONObject json = getJson("https://api.bilibili.com/x/relation/stat?vmid=" + enc(str));
        if (json.optInt("code") != 0) {
            return new JSONObject().put("likes", JSONObject.NULL);
        }
        JSONObject jSONObjectOptJSONObject = json.optJSONObject("data");
        return new JSONObject().put("likes", countCn(jSONObjectOptJSONObject == null ? 0L : jSONObjectOptJSONObject.optLong("likes")));
    }

    private static String dynText(JSONObject jSONObject) {
        JSONObject jSONObjectOptJSONObject;
        JSONObject jSONObjectOptJSONObject2 = jSONObject.optJSONObject("desc");
        if (jSONObjectOptJSONObject2 != null && !jSONObjectOptJSONObject2.optString("text").isEmpty()) {
            return jSONObjectOptJSONObject2.optString("text");
        }
        JSONObject jSONObjectOptJSONObject3 = jSONObject.optJSONObject("opus");
        if (jSONObjectOptJSONObject3 != null && (jSONObjectOptJSONObject = jSONObjectOptJSONObject3.optJSONObject("summary")) != null && !jSONObjectOptJSONObject.optString("text").isEmpty()) {
            return jSONObjectOptJSONObject.optString("text");
        }
        JSONObject jSONObjectOptJSONObject4 = jSONObject.optJSONObject("major");
        JSONObject jSONObjectOptJSONObject5 = jSONObjectOptJSONObject4 == null ? null : jSONObjectOptJSONObject4.optJSONObject("article");
        return jSONObjectOptJSONObject5 == null ? "" : jSONObjectOptJSONObject5.optString("title");
    }

    private static JSONObject dynVideo(JSONObject jSONObject) {
        JSONObject jSONObjectOptJSONObject = jSONObject.optJSONObject("major");
        JSONObject jSONObjectOptJSONObject2 = jSONObjectOptJSONObject == null ? null : jSONObjectOptJSONObject.optJSONObject("archive");
        if (jSONObjectOptJSONObject2 == null) {
            return null;
        }
        JSONObject jSONObjectOptJSONObject3 = jSONObjectOptJSONObject2.optJSONObject("stat");
        if (jSONObjectOptJSONObject3 == null) {
            jSONObjectOptJSONObject3 = new JSONObject();
        }
        String strOptString = jSONObjectOptJSONObject2.optString("duration_text");
        try {
            JSONObject jSONObjectPut = new JSONObject().put("id", jSONObjectOptJSONObject2.optString("bvid")).put("title", stripTags(jSONObjectOptJSONObject2.optString("title"))).put("cover", pic(jSONObjectOptJSONObject2.optString("cover")));
            if (strOptString.isEmpty()) {
                strOptString = durCn(jSONObjectOptJSONObject2.optLong("duration"));
            }
            return jSONObjectPut.put("dur", strOptString).put("meta", countCn(jSONObjectOptJSONObject3.optLong("play")) + "播放 · " + countCn(jSONObjectOptJSONObject3.optLong("danmaku")) + "弹幕");
        } catch (Exception unused) {
            return null;
        }
    }

    private static JSONArray dynPhotos(JSONObject jSONObject) {
        JSONObject jSONObjectOptJSONObject = jSONObject.optJSONObject("major");
        JSONObject jSONObjectOptJSONObject2 = jSONObjectOptJSONObject == null ? null : jSONObjectOptJSONObject.optJSONObject("draw");
        JSONArray jSONArrayOptJSONArray = jSONObjectOptJSONObject2 != null ? jSONObjectOptJSONObject2.optJSONArray("items") : null;
        JSONArray jSONArray = new JSONArray();
        for (int i = 0; jSONArrayOptJSONArray != null && i < jSONArrayOptJSONArray.length() && i < 9; i++) {
            JSONObject jSONObjectOptJSONObject3 = jSONArrayOptJSONArray.optJSONObject(i);
            if (jSONObjectOptJSONObject3 != null) {
                jSONArray.put(pic(jSONObjectOptJSONObject3.optString("src")));
            }
        }
        return jSONArray;
    }

    private static JSONObject dynMap(JSONObject jSONObject, int i) {
        String str;
        String str2;
        Object objPut;
        JSONObject jSONObjectDynMap;
        String strOptString;
        JSONObject jSONObjectOptJSONObject;
        if (jSONObject == null || i > 2) {
            return null;
        }
        try {
            JSONObject jSONObjectOptJSONObject2 = jSONObject.optJSONObject("modules");
            if (jSONObjectOptJSONObject2 == null) {
                jSONObjectOptJSONObject2 = new JSONObject();
            }
            JSONObject jSONObjectOptJSONObject3 = jSONObjectOptJSONObject2.optJSONObject("module_author");
            if (jSONObjectOptJSONObject3 == null) {
                jSONObjectOptJSONObject3 = new JSONObject();
            }
            JSONObject jSONObjectOptJSONObject4 = jSONObjectOptJSONObject2.optJSONObject("module_dynamic");
            if (jSONObjectOptJSONObject4 == null) {
                jSONObjectOptJSONObject4 = new JSONObject();
            }
            JSONObject jSONObjectOptJSONObject5 = jSONObjectOptJSONObject2.optJSONObject("module_stat");
            if (jSONObjectOptJSONObject5 == null) {
                jSONObjectOptJSONObject5 = new JSONObject();
            }
            String strOptString2 = jSONObject.optString("type");
            JSONObject jSONObjectDynVideo = dynVideo(jSONObjectOptJSONObject4);
            JSONArray jSONArrayDynPhotos = dynPhotos(jSONObjectOptJSONObject4);
            String strDynText = dynText(jSONObjectOptJSONObject4);
            if ("DYNAMIC_TYPE_AV".equals(strOptString2) || jSONObjectDynVideo != null) {
                str = "投稿了视频";
                str2 = "video";
            } else {
                str2 = "image";
                if ("DYNAMIC_TYPE_DRAW".equals(strOptString2) || jSONArrayDynPhotos.length() > 0) {
                    str = "发布了图文";
                } else if ("DYNAMIC_TYPE_FORWARD".equals(strOptString2)) {
                    str = "转发了动态";
                    str2 = "forward";
                } else if ("DYNAMIC_TYPE_ARTICLE".equals(strOptString2)) {
                    str = "发布了专栏";
                } else {
                    str = "发布了动态";
                    str2 = "text";
                }
            }
            JSONObject jSONObjectOptJSONObject6 = jSONObject.optJSONObject("orig");
            if (jSONObjectOptJSONObject6 == null || (jSONObjectDynMap = dynMap(jSONObjectOptJSONObject6, i + 1)) == null) {
                strDynText = strDynText;
                jSONObjectDynVideo = jSONObjectDynVideo;
                jSONArrayDynPhotos = jSONArrayDynPhotos;
                objPut = null;
            } else {
                String strOptString3 = jSONObjectDynMap.optString("text");
                if (!strOptString3.isEmpty() || (jSONObjectOptJSONObject = jSONObjectDynMap.optJSONObject("video")) == null) {
                    strOptString = strOptString3;
                } else {
                    jSONArrayDynPhotos = jSONArrayDynPhotos;
                    strOptString = jSONObjectOptJSONObject.optString("title");
                }
                objPut = new JSONObject().put("name", jSONObjectDynMap.optString("name")).put("ch", jSONObjectDynMap.optString("name").isEmpty() ? "?" : jSONObjectDynMap.optString("name").substring(0, 1)).put("face", jSONObjectDynMap.optString("face")).put("text", strOptString);
            }
            JSONObject jSONObjectOptJSONObject7 = jSONObjectOptJSONObject5.optJSONObject("like");
            JSONObject jSONObjectOptJSONObject8 = jSONObjectOptJSONObject5.optJSONObject("comment");
            JSONObject jSONObjectOptJSONObject9 = jSONObjectOptJSONObject5.optJSONObject("forward");
            String strOptString4 = jSONObjectOptJSONObject3.optString("name");
            JSONObject jSONObjectPut = new JSONObject().put("id", jSONObject.optString("id_str")).put("kind", str2).put("name", strOptString4).put("face", pic(jSONObjectOptJSONObject3.optString("face"))).put("ch", strOptString4.isEmpty() ? "?" : strOptString4.substring(0, 1)).put("time", relTime(jSONObjectOptJSONObject3.optLong("pub_ts"))).put("action", str).put("text", strDynText).put("video", jSONObjectDynVideo == null ? JSONObject.NULL : jSONObjectDynVideo).put("photos", jSONArrayDynPhotos);
            if (objPut == null) {
                objPut = JSONObject.NULL;
            }
            long jOptLong = 0;
            JSONObject jSONObjectPut2 = jSONObjectPut.put("quote", objPut).put("likes", jSONObjectOptJSONObject7 == null ? 0L : jSONObjectOptJSONObject7.optLong("count")).put("comments", jSONObjectOptJSONObject8 == null ? 0L : jSONObjectOptJSONObject8.optLong("count"));
            if (jSONObjectOptJSONObject9 != null) {
                jOptLong = jSONObjectOptJSONObject9.optLong("count");
            }
            return jSONObjectPut2.put("shares", jOptLong).put("authorMid", jSONObjectOptJSONObject3.optLong("mid"));
        } catch (Exception unused) {
            return null;
        }
    }

    /* offset 为 feed/all 的翻页游标（data.offset），空串表示第一页 */
    JSONObject feed(String offset) throws Exception {
        if (!hasLogin()) {
            return new JSONObject().put("login", false).put("items", new JSONArray());
        }
        try {
            String url = "https://api.bilibili.com/x/polymer/web-dynamic/v1/feed/all?type=all&page=1&timezone_offset=-480&features=itemOpusStyle,listOnlyfans,opusBigCover,onlyfansVote";
            if (offset != null && !offset.isEmpty()) {
                url = url + "&offset=" + enc(offset);
            }
            JSONObject json = getJson(url);
            if (json.optInt("code", 0) == -101) {
                clearSession();
                return new JSONObject().put("login", false).put("items", new JSONArray());
            }
            if (json.optInt("code", 0) != 0) {
                return new JSONObject().put("login", true).put("items", new JSONArray()).put("error", "feed code=" + json.optInt("code"));
            }
            JSONObject jSONObjectOptJSONObject = json.optJSONObject("data");
            JSONArray jSONArrayOptJSONArray = jSONObjectOptJSONObject == null ? null : jSONObjectOptJSONObject.optJSONArray("items");
            JSONArray jSONArray = new JSONArray();
            for (int i = 0; jSONArrayOptJSONArray != null && i < jSONArrayOptJSONArray.length(); i++) {
                JSONObject jSONObjectDynMap = dynMap(jSONArrayOptJSONArray.optJSONObject(i), 0);
                if (jSONObjectDynMap != null && !jSONObjectDynMap.optString("name").isEmpty()) {
                    jSONArray.put(jSONObjectDynMap);
                }
            }
            String nextOffset = jSONObjectOptJSONObject == null ? "" : jSONObjectOptJSONObject.optString("offset", "");
            boolean hasMore = jSONObjectOptJSONObject != null && jSONObjectOptJSONObject.optBoolean("has_more", false) && !nextOffset.isEmpty();
            return new JSONObject().put("login", true).put("items", jSONArray)
                    .put("hasMore", hasMore).put("offset", nextOffset);
        } catch (Exception e) {
            return new JSONObject().put("login", true).put("items", new JSONArray()).put("error", String.valueOf(e));
        }
    }

    JSONObject loginQr() throws Exception {
        JSONObject json = getJson("https://passport.bilibili.com/x/passport-login/web/qrcode/generate");
        if (json.optInt("code") != 0) {
            throw new ApiException("二维码获取失败");
        }
        JSONObject jSONObject = json.getJSONObject("data");
        return new JSONObject().put("url", jSONObject.optString("url")).put("key", jSONObject.optString("qrcode_key"));
    }

    JSONObject loginPoll(String str) throws Exception {
        JSONObject jSONObjectOptJSONObject = getJson("https://passport.bilibili.com/x/passport-login/web/qrcode/poll?qrcode_key=" + enc(str)).optJSONObject("data");
        if (jSONObjectOptJSONObject == null) {
            jSONObjectOptJSONObject = new JSONObject();
        }
        int iOptInt = jSONObjectOptJSONObject.optInt("code", -1);
        if (iOptInt == 0) {
            String strOptString = jSONObjectOptJSONObject.optString("url");
            if (!hasLogin() && strOptString != null && !strOptString.isEmpty()) {
                try {
                    fetch(strOptString, "https://passport.bilibili.com/", null, 20);
                } catch (Exception unused) {
                }
            }
            normalizeSession();
            saveSession();
        }
        return new JSONObject().put("code", iOptInt).put("msg", jSONObjectOptJSONObject.optString("message")).put("login", hasLogin());
    }

    JSONObject logout() {
        clearSession();
        JSONObject jSONObject = new JSONObject();
        try {
            jSONObject.put("login", false);
        } catch (Exception unused) {
        }
        return jSONObject;
    }

    HttpURLConnection openStream(String str, String str2) throws IOException {
        if (!allowed(hostOf(str), STREAM_HOSTS)) {
            throw new IOException("视频来源不在允许列表");
        }
        HttpURLConnection httpURLConnectionOpen = open(str, HOME, str2, 30);
        httpURLConnectionOpen.setRequestProperty("Accept", "*/*");
        httpURLConnectionOpen.setRequestProperty("Origin", "https://www.bilibili.com");
        httpURLConnectionOpen.setRequestProperty("Accept-Encoding", "identity");
        return httpURLConnectionOpen;
    }

    static String hostOf(String str) {
        try {
            String host = new URL(str).getHost();
            return host == null ? "" : host.toLowerCase(Locale.US);
        } catch (Exception unused) {
            return "";
        }
    }

    static boolean allowed(String str, List<String> list) {
        if (str != null && !str.isEmpty()) {
            for (String str2 : list) {
                if (str.equals(str2.substring(1)) || str.endsWith(str2)) {
                    return true;
                }
            }
        }
        return false;
    }

    static String decode(String str) {
        try {
            return URLDecoder.decode(str, "UTF-8");
        } catch (Exception unused) {
            return str;
        }
    }
}
