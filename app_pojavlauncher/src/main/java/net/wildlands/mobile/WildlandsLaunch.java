package net.wildlands.mobile;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Writer;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * JVM-аргументы для запуска аккаунта Wildlands через authlib-injector — как десктопный лаунчер:
 *   -javaagent:authlib-injector.jar=<authUrl>
 *   -Dauthlibinjector.yggdrasil.prefetched=<base64(GET authUrl/)>
 *   -Dwildlands.server=<host:port>
 * authlib-injector.jar зашит в assets (assets/wildlands/authlib-injector.jar).
 */
public final class WildlandsLaunch {
    private static final String TAG = "Wildlands";
    private WildlandsLaunch() {}

    public static List<String> extraJvmArgs(Context ctx, String authUrl, String serverAddress) {
        List<String> out = new ArrayList<>();
        if (authUrl == null || authUrl.isEmpty()) return out;
        authUrl = authUrl.replaceAll("/+$", "");
        try {
            File jar = ensureAuthlib(ctx);
            if (jar != null) {
                out.add("-javaagent:" + jar.getAbsolutePath() + "=" + authUrl);
                String meta = prefetchMeta(ctx, authUrl);
                if (meta != null) out.add("-Dauthlibinjector.yggdrasil.prefetched=" + meta);
            }
            if (serverAddress != null && !serverAddress.isEmpty())
                out.add("-Dwildlands.server=" + serverAddress);
        } catch (Throwable e) {
            // Запуск не роняем: без authlib игра всё равно стартует (просто без входа на сервер Wildlands).
            Log.e(TAG, "authlib args failed", e);
        }
        return out;
    }

    private static File wlDir(Context ctx) {
        File d = new File(ctx.getFilesDir(), "wildlands");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** Копируем authlib-injector.jar из assets в приватную папку (один раз). */
    private static File ensureAuthlib(Context ctx) {
        File jar = new File(wlDir(ctx), "authlib-injector.jar");
        if (jar.exists() && jar.length() > 0) return jar;
        try (InputStream in = ctx.getAssets().open("wildlands/authlib-injector.jar");
             OutputStream os = new FileOutputStream(jar)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            return jar;
        } catch (Throwable e) {
            Log.e(TAG, "authlib-injector.jar не найден в assets", e);
            return null;
        }
    }

    /** base64(GET authUrl/) для prefetched; кэшируем на случай офлайна. */
    private static String prefetchMeta(Context ctx, String authUrl) {
        File cache = new File(wlDir(ctx), "authmeta.b64");
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(authUrl + "/").openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            if (c.getResponseCode() == 200) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                try (InputStream in = c.getInputStream()) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                }
                String b64 = android.util.Base64.encodeToString(bos.toByteArray(), android.util.Base64.NO_WRAP);
                try (Writer w = new FileWriter(cache)) { w.write(b64); }
                return b64;
            }
        } catch (Throwable ignored) {
            // упадём на кэш ниже
        }
        try (BufferedReader r = new BufferedReader(new FileReader(cache))) {
            return r.readLine();
        } catch (Throwable e) {
            return null;
        }
    }
}
