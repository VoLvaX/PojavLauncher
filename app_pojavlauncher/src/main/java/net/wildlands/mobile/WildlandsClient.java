package net.wildlands.mobile;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.*;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import java.security.spec.MGF1ParameterSpec;

/**
 * Клиент сервера Wildlands для телефонного лаунчера (на базе PojavLauncher).
 * Говорит с теми же /wl/-эндпоинтами, что и десктопный лаунчер: вход/регистрация через запечатанный
 * RSA-OAEP(SHA-256) секрет, Bearer-токен, билет на вход, подписанный Ed25519 манифест сборки.
 *
 * Специально без сторонних библиотек и без java.net.http (нет на старых Android) — только HttpURLConnection
 * и javax.crypto, чтобы собиралось и работало на всех версиях Android, где живёт PojavLauncher.
 */
public final class WildlandsClient {
    public final String baseUrl;
    public WildlandsClient(String baseUrl) { this.baseUrl = baseUrl.replaceAll("/+$", ""); }

    public String accessToken, clientToken, nick, accountId;

    // ---- отпечаток устройства: как на ПК sha256("wildlands-device-v1:"+ID), только ID — Android ID ----
    public static String deviceHash(String androidId) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(("wildlands-device-v1:" + androidId).getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (byte x : h) b.append(String.format("%02x", x));
            return b.toString();
        } catch (GeneralSecurityException e) { throw new RuntimeException(e); }
    }

    // ---- запечатать пароль открытым ключом сервера (RSA-OAEP SHA-256, как у десктопа) ----
    private String sealSecret(String nick, String password) throws Exception {
        String pem = ((Map<?, ?>) Json.parse(get("/wl/key", null))).get("key").toString();
        byte[] der = android.util.Base64.decode(pem.replaceAll("-----[^-]+-----", "").replaceAll("\\s", ""), android.util.Base64.DEFAULT);
        PublicKey pub = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        Cipher c = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        c.init(Cipher.ENCRYPT_MODE, pub, new OAEPParameterSpec("SHA-256", "MGF1", new MGF1ParameterSpec("SHA-256"), PSource.PSpecified.DEFAULT));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("p", password); payload.put("n", nick); payload.put("t", System.currentTimeMillis());
        return android.util.Base64.encodeToString(c.doFinal(Json.write(payload).getBytes(StandardCharsets.UTF_8)), android.util.Base64.NO_WRAP);
    }

    public void register(String nick, String password, String androidId) throws Exception { auth("/wl/register", nick, password, androidId); }
    public void login(String nick, String password, String androidId) throws Exception { auth("/wl/login", nick, password, androidId); }

    private void auth(String route, String nick, String password, String androidId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("nick", nick);
        body.put("secret", sealSecret(nick, password));
        body.put("clientToken", clientToken != null ? clientToken : UUID.randomUUID().toString());
        body.put("device", deviceHash(androidId));
        Map<?, ?> r = (Map<?, ?>) Json.parse(post(route, Json.write(body), null));
        this.accessToken = str(r, "accessToken");
        this.clientToken = str(r, "clientToken");
        Map<?, ?> acc = (Map<?, ?>) r.get("account");
        this.nick = str(acc, "nick");
        this.accountId = str(acc, "id");
    }

    /** Текущий аккаунт (ник, скин, бан и т.п.). */
    public Map<?, ?> me() throws Exception { return (Map<?, ?>) Json.parse(get("/wl/me", accessToken)); }

    /** Билет на вход — вызывается перед запуском игры (как heartbeat на ПК). */
    public Map<?, ?> play() throws Exception { return (Map<?, ?>) Json.parse(post("/wl/play", "{}", accessToken)); }

    /** Проверенный манифест сборки: скачиваем конверт, проверяем подпись Ed25519, возвращаем разобранный JSON. */
    public Map<?, ?> pack(String expectedPublicKeyB64) throws Exception {
        Map<?, ?> env = (Map<?, ?>) Json.parse(get("/wl/pack", null));
        String manifest = str(env, "manifest");
        byte[] sig = android.util.Base64.decode(str(env, "signature"), android.util.Base64.DEFAULT);
        byte[] keyDer = android.util.Base64.decode(expectedPublicKeyB64, android.util.Base64.DEFAULT);
        PublicKey pub = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(keyDer));
        Signature s = Signature.getInstance("Ed25519");
        s.initVerify(pub); s.update(manifest.getBytes(StandardCharsets.UTF_8));
        if (!s.verify(sig)) throw new SecurityException("подпись сборки неверна — отклонено");
        return (Map<?, ?>) Json.parse(manifest);
    }

    /** Скачать один файл сборки по SHA-1 в dest, проверить хеш. */
    public void downloadPackFile(String sha1, File dest) throws Exception {
        dest.getParentFile().mkdirs();
        HttpURLConnection c = open("/wl/pack/files/" + sha1, "GET", null);
        try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(dest)) {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] buf = new byte[1 << 16]; int n;
            while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); md.update(buf, 0, n); }
            StringBuilder b = new StringBuilder();
            for (byte x : md.digest()) b.append(String.format("%02x", x));
            if (!b.toString().equals(sha1)) { dest.delete(); throw new IOException("хеш файла не совпал: " + sha1); }
        }
    }

    // ---------- HTTP ----------
    private HttpURLConnection open(String path, String method, String bearer) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(baseUrl + path).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(15000); c.setReadTimeout(60000);
        if (bearer != null) c.setRequestProperty("Authorization", "Bearer " + bearer);
        return c;
    }
    private String get(String path, String bearer) throws IOException { return send(open(path, "GET", bearer), null); }
    private String post(String path, String body, String bearer) throws IOException {
        HttpURLConnection c = open(path, "POST", bearer);
        c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json");
        return send(c, body);
    }
    private String send(HttpURLConnection c, String body) throws IOException {
        if (body != null) try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
        int code = c.getResponseCode();
        InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        if (in != null) { byte[] buf = new byte[8192]; int n; while ((n = in.read(buf)) > 0) bos.write(buf, 0, n); }
        String text = bos.toString("UTF-8");
        if (code >= 400) throw new IOException("HTTP " + code + ": " + text);
        return text;
    }
    private static String str(Map<?, ?> m, String k) { Object v = m.get(k); return v == null ? null : v.toString(); }
}
