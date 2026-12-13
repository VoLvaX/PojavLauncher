package net.wildlands.mobile;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import net.kdt.pojavlaunch.LauncherActivity;
import net.kdt.pojavlaunch.PojavProfile;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.value.MinecraftAccount;

/**
 * Стартовый экран входа на сервер Wildlands.
 * Ник/пароль -> WildlandsClient (вход/регистрация против живого сервера) -> MinecraftAccount -> основной экран Pojav.
 */
public class WildlandsLoginActivity extends Activity {
    private EditText mNick, mPass;
    private Button mLogin, mRegister;
    private TextView mStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Уже вошли ранее — сразу на основной экран.
        try {
            String cur = PojavProfile.getCurrentProfileName(this);
            if (cur != null && !cur.isEmpty()) {
                MinecraftAccount acc = MinecraftAccount.load(cur);
                if (acc != null && acc.isWildlands && acc.accessToken != null && !acc.accessToken.equals("0")) {
                    goMain();
                    return;
                }
            }
        } catch (Throwable ignored) {}

        setContentView(buildUi());
    }

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF15171B);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(24);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("WILDLANDS");
        title.setTextColor(0xFFE8B23A);
        title.setTextSize(30);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(4));
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Вход на сервер");
        sub.setTextColor(0xFF9AA0A6);
        sub.setTextSize(15);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, 0, 0, dp(24));
        root.addView(sub);

        mNick = new EditText(this);
        styleField(mNick, "Ник");
        mNick.setInputType(InputType.TYPE_CLASS_TEXT);
        mNick.setSingleLine(true);
        root.addView(mNick, fieldParams());

        mPass = new EditText(this);
        styleField(mPass, "Пароль");
        mPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        mPass.setSingleLine(true);
        root.addView(mPass, fieldParams());

        mLogin = new Button(this);
        mLogin.setText("Войти");
        mLogin.setAllCaps(false);
        mLogin.setOnClickListener(v -> submit(false));
        root.addView(mLogin, fieldParams());

        mRegister = new Button(this);
        mRegister.setText("Регистрация");
        mRegister.setAllCaps(false);
        mRegister.setOnClickListener(v -> submit(true));
        root.addView(mRegister, fieldParams());

        mStatus = new TextView(this);
        mStatus.setTextColor(0xFFF28B82);
        mStatus.setTextSize(14);
        mStatus.setGravity(Gravity.CENTER);
        mStatus.setPadding(0, dp(16), 0, 0);
        root.addView(mStatus);

        scroll.addView(root);
        return scroll;
    }

    private void submit(boolean register) {
        final String nick = mNick.getText().toString().trim();
        final String pass = mPass.getText().toString();
        if (nick.isEmpty() || pass.isEmpty()) {
            mStatus.setText("Введите ник и пароль");
            return;
        }
        setBusy(true);
        mStatus.setText(register ? "Регистрация…" : "Вход…");
        new Thread(() -> {
            try {
                String androidId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
                WildlandsClient c = new WildlandsClient(WildlandsConfig.AUTH_URL);
                if (register) c.register(nick, pass, androidId);
                else c.login(nick, pass, androidId);

                MinecraftAccount acc = new MinecraftAccount();
                acc.username = c.nick != null ? c.nick : nick;
                acc.accessToken = c.accessToken;
                acc.clientToken = c.clientToken != null ? c.clientToken : "0";
                acc.profileId = c.accountId != null ? c.accountId : "00000000-0000-0000-0000-000000000000";
                acc.xuid = "";
                acc.isMicrosoft = false;
                acc.isWildlands = true;
                acc.wlAuthUrl = WildlandsConfig.AUTH_URL;
                acc.save(Tools.DIR_ACCOUNT_NEW + "/" + acc.username + ".json");
                PojavProfile.setCurrentProfile(this, acc.username);

                runOnUiThread(this::goMain);
            } catch (Throwable e) {
                final String msg = friendly(e);
                runOnUiThread(() -> {
                    mStatus.setText(msg);
                    setBusy(false);
                });
            }
        }).start();
    }

    private void goMain() {
        startActivity(new Intent(this, LauncherActivity.class));
        finish();
    }

    private void setBusy(boolean busy) {
        mLogin.setEnabled(!busy);
        mRegister.setEnabled(!busy);
        mNick.setEnabled(!busy);
        mPass.setEnabled(!busy);
    }

    /** Понятное сообщение об ошибке по HTTP-коду из WildlandsClient. */
    private static String friendly(Throwable e) {
        String m = e.getMessage() == null ? "" : e.getMessage();
        if (m.contains("HTTP 401") || m.contains("HTTP 403")) return "Неверный ник или пароль";
        if (m.contains("HTTP 409")) return "Ник занят или аккаунт привязан к другому устройству";
        if (m.contains("HTTP 429")) return "Слишком много попыток, попробуйте позже";
        if (m.contains("HTTP 404")) return "Сервер недоступен (404)";
        if (e instanceof java.net.UnknownHostException || e instanceof java.net.ConnectException
                || e instanceof java.net.SocketTimeoutException)
            return "Нет связи с сервером. Проверьте интернет.";
        return "Ошибка входа: " + m;
    }

    private void styleField(EditText e, String hint) {
        e.setHint(hint);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(0xFF6B7178);
        e.setTextSize(16);
    }

    private LinearLayout.LayoutParams fieldParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(8);
        return p;
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
