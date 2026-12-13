package net.wildlands.mobile;

/** Единые настройки сервера Wildlands для мобильного лаунчера. */
public final class WildlandsConfig {
    /** Веб-API плагина WildlandsAuth (он же корень yggdrasil для authlib-injector). */
    public static final String AUTH_URL = "http://fra14.joinserver.xyz:25945";

    /** Адрес игрового сервера по умолчанию (на запуске берём из манифеста сборки, это запасной вариант). */
    public static final String SERVER_ADDRESS = "fra14.joinserver.xyz:25566";

    /** Публичный ключ подписи сборки (Ed25519, base64 X.509 SPKI). Заполняется для Этапа B. */
    public static final String PACK_PUBLIC_KEY = "";

    private WildlandsConfig() {}
}
